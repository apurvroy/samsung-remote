package com.example.samsungremote.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.samsungremote.network.TvAutoConnector
import com.example.samsungremote.network.TvConnectionState
import com.example.samsungremote.network.TvDeviceInfo
import com.example.samsungremote.network.WifiTvRemote
import com.example.samsungremote.network.isConnected
import com.example.samsungremote.profile.RemoteCommand
import com.example.samsungremote.profile.TvProfile
import com.example.samsungremote.remote.CommandRouter
import com.example.samsungremote.remote.RemoteError
import com.example.samsungremote.remote.RemoteRepository
import com.example.samsungremote.remote.SendResult
import com.example.samsungremote.remote.Transport
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class RemoteUiState(
    val irSupported: Boolean,
    val profiles: List<TvProfile>,
    val selectedProfile: TvProfile?,
    /** Last command that reached the TV. */
    val lastSent: RemoteCommand? = null,
    /** Incremented on every successful send; blinks the LED. */
    val sendCount: Int = 0,
    /** Error to show once; cleared through [RemoteViewModel.onMessageShown]. */
    val error: RemoteError? = null,
    /** Confirmation to show once; cleared through [RemoteViewModel.onMessageShown]. */
    val notice: RemoteNotice? = null,
    val wifi: TvConnectionState = TvConnectionState.NotSetUp,
    val tvName: String? = null,
    val connectionDialogVisible: Boolean = false,
    val search: TvSearchState = TvSearchState.Idle,
    /** A wake-up signal went out and the app is waiting for the TV to come back on Wi-Fi. */
    val waking: Boolean = false,
) {
    /** Whether a button press can reach the TV right now. */
    val canSend: Boolean get() = irSupported || wifi.isConnected
}

sealed interface TvSearchState {
    data object Idle : TvSearchState
    data object Searching : TvSearchState
    /** Several TVs were found and none is the remembered one. */
    data class Choose(val network: String, val tvs: List<TvDeviceInfo>) : TvSearchState
}

sealed interface RemoteNotice {
    data class WifiConnected(val tvName: String) : RemoteNotice
    data object WifiForgotten : RemoteNotice
    /** Power-on went out as a Wake-on-LAN packet only (no IR on this phone). */
    data object WakeSignalSent : RemoteNotice
}

class RemoteViewModel(
    repository: RemoteRepository,
    private val router: CommandRouter,
    private val wifiRemote: WifiTvRemote,
    private val autoConnector: TvAutoConnector,
    private val savedTvName: () -> String? = { null },
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        repository.availableProfiles().let { profiles ->
            RemoteUiState(
                irSupported = repository.isIrSupported(),
                profiles = profiles,
                selectedProfile = profiles.firstOrNull(),
                error = if (profiles.isEmpty()) RemoteError.ProfileNotFound(null) else null,
                wifi = wifiRemote.connectionState.value,
                tvName = savedTvName(),
            )
        }
    )
    val uiState: StateFlow<RemoteUiState> = _uiState.asStateFlow()

    private var connectJob: Job? = null
    private var wakeJob: Job? = null
    /** Keeps keyboard input in the order it was typed. */
    private val keyboardOrder = Mutex()
    private var pauseNext = true

    init {
        viewModelScope.launch {
            wifiRemote.connectionState.collect { state -> _uiState.update { it.copy(wifi = state) } }
        }
        connectAutomatically(userInitiated = false)
    }

    private val profile: TvProfile? get() = _uiState.value.selectedProfile

    // ---- Buttons ----

    fun onCommand(command: RemoteCommand) {
        viewModelScope.launch { send(command) }
    }

    /** Sends one key and reports the outcome in the UI state. Returns whether it reached the TV. */
    private suspend fun send(command: RemoteCommand): Boolean {
        val result = router.send(profile, command)
        when (result) {
            is SendResult.Sent -> {
                _uiState.update { it.copy(lastSent = command, sendCount = it.sendCount + 1) }
                if (result.via == setOf(Transport.WAKE_ON_LAN)) showNotice(RemoteNotice.WakeSignalSent)
                if (Transport.WAKE_ON_LAN in result.via) reconnectAfterWake()
            }
            is SendResult.Failed -> showError(result.error)
        }
        // Went over IR because Wi-Fi was down: try to get Wi-Fi back for the next press.
        if (!_uiState.value.wifi.isConnected) connectAutomatically(userInitiated = false)
        return result is SendResult.Sent
    }

    // ---- The phone's number keyboard ----

    /** A digit typed on the phone's number keyboard is pressed as that number key on the TV. */
    fun onKeyboardDigits(typed: String) {
        val digits = typed.filter(Char::isDigit)
        if (digits.isEmpty()) return
        viewModelScope.launch {
            keyboardOrder.withLock { digits.forEach { send(RemoteCommand.digit(it.digitToInt())) } }
        }
    }

    /** Enter on the phone's keyboard presses OK. */
    fun onKeyboardEnter() {
        viewModelScope.launch { keyboardOrder.withLock { send(RemoteCommand.OK) } }
    }

    /**
     * One key for play and pause. The TV has two separate keys and doesn't say whether it is
     * playing, so the presses alternate, starting with pause (the usual first need). If the TV
     * and the app get out of step, one more press puts them back.
     */
    fun onPlayPause() {
        onCommand(if (pauseNext) RemoteCommand.PAUSE else RemoteCommand.PLAY)
        pauseNext = !pauseNext
    }

    /**
     * The phone's own volume keys. Returns false when nothing can reach the TV, so the keys
     * keep changing the phone's volume.
     */
    fun onVolumeKey(up: Boolean): Boolean {
        if (!_uiState.value.canSend) return false
        onCommand(if (up) RemoteCommand.VOLUME_UP else RemoteCommand.VOLUME_DOWN)
        return true
    }

    /**
     * A TV takes several seconds to start after a wake-up signal. Keeps trying its remembered
     * address so the remote is ready as soon as the TV is.
     */
    private fun reconnectAfterWake() {
        if (wakeJob?.isActive == true) return
        wakeJob = viewModelScope.launch {
            _uiState.update { it.copy(waking = true) }
            try {
                repeat(WAKE_ATTEMPTS) {
                    if (_uiState.value.wifi.isConnected) return@launch
                    delay(WAKE_RETRY_MS)
                    if (autoConnector.reconnect()) return@launch
                }
            } finally {
                _uiState.update { it.copy(waking = false) }
            }
        }
    }

    fun onProfileSelected(profileId: String) {
        val selected = _uiState.value.profiles.firstOrNull { it.id == profileId }
        _uiState.update {
            if (selected == null) it.copy(error = RemoteError.ProfileNotFound(profileId))
            else it.copy(selectedProfile = selected)
        }
    }

    // ---- Wi-Fi connection ----

    /** App came to the foreground: the TV may have been turned on meanwhile. */
    fun onResume() {
        if (!_uiState.value.wifi.isConnected) connectAutomatically(userInitiated = false)
    }

    fun onConnectionOpen() = _uiState.update { it.copy(connectionDialogVisible = true) }

    fun onConnectionDismiss() = _uiState.update { it.copy(connectionDialogVisible = false) }

    fun onSearchAgain() = connectAutomatically(userInitiated = true)

    fun onChooseTv(tv: TvDeviceInfo) = runConnect(userInitiated = true) { autoConnector.connectTo(tv) }

    fun onConnectAddress(address: String) = runConnect(userInitiated = true) { autoConnector.connectToAddress(address) }

    fun onForgetTv() {
        connectJob?.cancel()
        wakeJob?.cancel()
        wifiRemote.forget()
        _uiState.update {
            it.copy(wifi = wifiRemote.connectionState.value, tvName = null, search = TvSearchState.Idle, waking = false)
        }
        showNotice(RemoteNotice.WifiForgotten)
    }

    private fun connectAutomatically(userInitiated: Boolean) =
        runConnect(userInitiated) { autoConnector.autoConnect() }

    /**
     * Runs one connection attempt at a time. Background attempts stay quiet on failure (the
     * status chip shows the state); attempts the user started report errors.
     */
    private fun runConnect(userInitiated: Boolean, attempt: suspend () -> TvAutoConnector.Result) {
        if (connectJob?.isActive == true) {
            if (!userInitiated) return
            connectJob?.cancel()
        }
        connectJob = viewModelScope.launch {
            _uiState.update { it.copy(search = TvSearchState.Searching, error = if (userInitiated) null else it.error) }
            when (val result = attempt()) {
                is TvAutoConnector.Result.Connected -> {
                    // Quietly reconnecting to the same TV doesn't need a message every time.
                    val quiet = !userInitiated && _uiState.value.tvName == result.tv.name
                    _uiState.update {
                        it.copy(search = TvSearchState.Idle, tvName = result.tv.name, connectionDialogVisible = false)
                    }
                    if (!quiet) showNotice(RemoteNotice.WifiConnected(result.tv.name))
                }
                is TvAutoConnector.Result.ChooseTv -> _uiState.update {
                    it.copy(search = TvSearchState.Choose(result.network, result.tvs), connectionDialogVisible = true)
                }
                is TvAutoConnector.Result.Failed -> {
                    _uiState.update { it.copy(search = TvSearchState.Idle) }
                    if (userInitiated) showError(result.error)
                }
            }
        }
    }

    // ---- Messages ----

    private fun showError(error: RemoteError) = _uiState.update { it.copy(error = error, notice = null) }

    private fun showNotice(notice: RemoteNotice) = _uiState.update { it.copy(notice = notice, error = null) }

    fun onMessageShown() = _uiState.update { it.copy(error = null, notice = null) }

    companion object {
        /** About 30 seconds in total, enough for a TV to start and rejoin the Wi-Fi. */
        const val WAKE_ATTEMPTS = 8
        const val WAKE_RETRY_MS = 3_000L

        fun factory(
            repository: RemoteRepository,
            router: CommandRouter,
            wifiRemote: WifiTvRemote,
            autoConnector: TvAutoConnector,
            savedTvName: () -> String?,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { RemoteViewModel(repository, router, wifiRemote, autoConnector, savedTvName) }
        }
    }
}
