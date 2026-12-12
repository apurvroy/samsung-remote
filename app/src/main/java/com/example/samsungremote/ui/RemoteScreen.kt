package com.example.samsungremote.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.samsungremote.R
import com.example.samsungremote.network.TvConnectionState
import com.example.samsungremote.network.TvDeviceInfo
import com.example.samsungremote.network.isConnected
import com.example.samsungremote.profile.RemoteCommand
import com.example.samsungremote.profile.catalog.SamsungTvProfiles
import com.example.samsungremote.ui.components.ConnectionSheet
import com.example.samsungremote.ui.components.DirectionPad
import com.example.samsungremote.ui.components.RemoteKey
import com.example.samsungremote.ui.components.Rocker
import com.example.samsungremote.ui.components.RoundIconKey
import com.example.samsungremote.ui.components.Segment
import com.example.samsungremote.ui.components.SegmentedSwitch
import com.example.samsungremote.ui.components.TouchPad
import com.example.samsungremote.ui.components.hostOrNull
import com.example.samsungremote.ui.components.statusColor
import com.example.samsungremote.ui.theme.SamsungRemoteTheme

/** Everything the screen can ask the ViewModel to do. */
class RemoteActions(
    val onCommand: (RemoteCommand) -> Unit = {},
    val onPlayPause: () -> Unit = {},
    val onKeyboardDigits: (String) -> Unit = {},
    val onKeyboardEnter: () -> Unit = {},
    val onResume: () -> Unit = {},
    val onConnectionOpen: () -> Unit = {},
    val onConnectionDismiss: () -> Unit = {},
    val onSearchAgain: () -> Unit = {},
    val onChooseTv: (TvDeviceInfo) -> Unit = {},
    val onConnectAddress: (String) -> Unit = {},
    val onForgetTv: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
)

/** What the main control area shows: arrow keys or a swipe pad. */
enum class ControlMode { DPAD, TOUCHPAD }

/**
 * The main control area takes the height a tall screen has to spare, within these limits, so
 * there's no empty band above it. It is the same size in both modes.
 */
private val ControlAreaMinHeight = 280.dp
private val ControlAreaMaxHeight = 440.dp

/** Height of everything on the screen except the main control area. */
private val FixedContentHeight = 372.dp

private val RemoteWidth = Modifier.widthIn(max = 380.dp).fillMaxWidth()

@Composable
fun RemoteScreen(viewModel: RemoteViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actions = remember(viewModel) {
        RemoteActions(
            onCommand = viewModel::onCommand,
            onPlayPause = viewModel::onPlayPause,
            onKeyboardDigits = viewModel::onKeyboardDigits,
            onKeyboardEnter = viewModel::onKeyboardEnter,
            onResume = viewModel::onResume,
            onConnectionOpen = viewModel::onConnectionOpen,
            onConnectionDismiss = viewModel::onConnectionDismiss,
            onSearchAgain = viewModel::onSearchAgain,
            onChooseTv = viewModel::onChooseTv,
            onConnectAddress = viewModel::onConnectAddress,
            onForgetTv = viewModel::onForgetTv,
            onMessageShown = viewModel::onMessageShown,
        )
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { actions.onResume() }
    RemoteScreen(state, actions)
}

/**
 * One quiet column: who the remote is talking to at the top, the controls anchored at the
 * bottom where the thumb is. On a short screen the column scrolls instead of shrinking keys.
 */
@Composable
fun RemoteScreen(state: RemoteUiState, actions: RemoteActions) {
    val snackbarHostState = remember { SnackbarHostState() }
    // While the connection sheet is open it shows errors itself; a snackbar would sit behind it.
    val errorInSheet = state.connectionDialogVisible && state.error != null
    val message = (state.error?.userMessage() ?: state.notice?.userMessage()).takeUnless { errorInSheet }
    val connectLabel = stringResource(R.string.action_connect)
    LaunchedEffect(state.error, state.notice, errorInSheet) {
        if (message != null) {
            // A newer message restarts this effect, which cancels (and dismisses) this snackbar.
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = if (state.error?.offersConnection == true) connectLabel else null,
            )
            actions.onMessageShown()
            if (result == SnackbarResult.ActionPerformed) actions.onConnectionOpen()
        }
    }

    var keyboardOpen by rememberSaveable { mutableStateOf(false) }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(RemoteWidth, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Header(state, actions)
                    if (keyboardOpen) {
                        NumberKeyboard(actions, onClose = { keyboardOpen = false })
                    }
                }
                Controls(
                    state = state,
                    actions = actions,
                    controlAreaHeight = (this@BoxWithConstraints.maxHeight - FixedContentHeight)
                        .coerceIn(ControlAreaMinHeight, ControlAreaMaxHeight),
                    keyboardOpen = keyboardOpen,
                    onKeyboard = { keyboardOpen = !keyboardOpen },
                    modifier = RemoteWidth.padding(top = 20.dp),
                )
            }
        }
    }

    if (state.connectionDialogVisible) {
        ConnectionSheet(
            state = state.wifi,
            tvName = state.tvName,
            search = state.search,
            error = state.error,
            onChooseTv = actions.onChooseTv,
            onSearchAgain = actions.onSearchAgain,
            onConnectAddress = actions.onConnectAddress,
            onForget = actions.onForgetTv,
            onDismiss = actions.onConnectionDismiss,
        )
    }
}

private val RemoteUiState.busy: Boolean
    get() = search == TvSearchState.Searching || waking ||
        wifi is TvConnectionState.Connecting || wifi is TvConnectionState.WaitingForApproval

/**
 * The TV's name with a one-line status under it (tap to manage the connection), and Power.
 */
@Composable
private fun Header(state: RemoteUiState, actions: RemoteActions) {
    val colors = MaterialTheme.colorScheme
    val wifi = state.wifi
    val defaultName = stringResource(R.string.status_default_tv)
    val (title, subtitle) = when {
        wifi is TvConnectionState.Connected ->
            (state.tvName ?: defaultName) to stringResource(R.string.status_wifi_route, wifi.host)
        wifi is TvConnectionState.WaitingForApproval ->
            stringResource(R.string.wifi_state_approval) to (state.tvName ?: wifi.host)
        state.waking ->
            stringResource(R.string.status_waking) to stringResource(R.string.status_waking_detail)
        wifi is TvConnectionState.Connecting ->
            stringResource(R.string.wifi_state_connecting) to (state.tvName ?: wifi.host)
        state.search == TvSearchState.Searching && !state.irSupported ->
            stringResource(R.string.status_searching) to (state.tvName ?: wifi.hostOrNull ?: "")
        state.irSupported ->
            (state.tvName ?: defaultName) to stringResource(R.string.status_ir_route)
        else ->
            (state.tvName ?: stringResource(R.string.status_not_connected)) to stringResource(R.string.status_tap_to_connect)
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        RemoteKey(
            onPress = actions.onConnectionOpen,
            contentDescription = stringResource(R.string.btn_connection),
            modifier = Modifier.weight(1f).semantics { stateDescription = "$title. $subtitle" },
            shape = RoundedCornerShape(16.dp),
            contentColor = colors.onSurface,
        ) {
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.busy && !wifi.isConnected) {
                        CircularProgressIndicator(Modifier.size(10.dp), strokeWidth = 1.5.dp)
                    } else {
                        Box(Modifier.size(8.dp).background(wifi.statusColor(), CircleShape))
                    }
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        TransmitLed(state.sendCount)
        RoundIconKey(
            icon = ImageVector.vectorResource(R.drawable.ic_power),
            contentDescription = stringResource(R.string.btn_power),
            onPress = { actions.onCommand(RemoteCommand.POWER) },
            size = 56,
            tint = colors.error,
        )
    }
}

/**
 * The phone's number keyboard as the remote's number keys. There is nothing to look at here: an
 * invisible field, kept empty, takes each digit as it is typed and passes it on.
 *
 * It closes when the keyboard is dismissed, by Back or by the keyboard's own hide button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NumberKeyboard(actions: RemoteActions, onClose: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val close = {
        focusManager.clearFocus()
        onClose()
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    BackHandler(onBack = close)

    val keyboardVisible = WindowInsets.isImeVisible
    var wasVisible by remember { mutableStateOf(false) }
    LaunchedEffect(keyboardVisible) {
        if (keyboardVisible) wasVisible = true else if (wasVisible) close()
    }

    BasicTextField(
        value = "",
        onValueChange = actions.onKeyboardDigits,
        modifier = Modifier.size(1.dp).alpha(0f).focusRequester(focusRequester),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { actions.onKeyboardEnter() }),
    )
}

/**
 * Shown on phones without IR until a TV is connected: what to do, and a button that does it.
 * It floats over the main control area, which can't do anything until then.
 */
@Composable
private fun SetupCard(state: RemoteUiState, actions: RemoteActions, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        shadowElevation = 12.dp,
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.titleMedium)
            Text(
                when {
                    state.wifi is TvConnectionState.WaitingForApproval -> stringResource(R.string.setup_allow)
                    state.wifi is TvConnectionState.NotSetUp -> stringResource(R.string.setup_body)
                    else -> stringResource(R.string.setup_body_known, state.tvName ?: stringResource(R.string.status_default_tv))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = actions.onSearchAgain, enabled = !state.busy) {
                    Text(stringResource(if (state.busy) R.string.wifi_state_searching else R.string.setup_find))
                }
                TextButton(onClick = actions.onConnectionOpen) { Text(stringResource(R.string.setup_enter_address)) }
            }
        }
    }
}

/**
 * The controls, bottom-up in order of use: volume and channel at the thumbs with Back, Home,
 * Mute and Play/Pause between them; above that the mode switch and the keyboard key; above that
 * the main control area (arrow keys or touchpad).
 */
@Composable
private fun Controls(
    state: RemoteUiState,
    actions: RemoteActions,
    controlAreaHeight: Dp,
    keyboardOpen: Boolean,
    onKeyboard: () -> Unit,
    modifier: Modifier,
) {
    val onCommand = actions.onCommand
    var mode by rememberSaveable { mutableStateOf(ControlMode.DPAD) }
    // Without IR or Wi-Fi nothing can reach the TV; keep the keys but make that obvious.
    val dim = Modifier.alpha(if (state.canSend) 1f else 0.4f)
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Crossfade(targetState = mode, modifier = dim, label = "control mode") { current ->
                BoxWithConstraints(Modifier.fillMaxWidth().height(controlAreaHeight), contentAlignment = Alignment.Center) {
                    when (current) {
                        ControlMode.DPAD -> DirectionPad(onCommand = onCommand, size = minOf(maxWidth, maxHeight, 320.dp))
                        ControlMode.TOUCHPAD -> TouchPad(onCommand = onCommand, modifier = Modifier.fillMaxSize())
                    }
                }
            }
            // Without IR, Wi-Fi is the only way to reach the TV: lead the user to it.
            androidx.compose.animation.AnimatedVisibility(visible = !state.canSend, enter = fadeIn(), exit = fadeOut()) {
                SetupCard(state, actions)
            }
        }

        Row(dim, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            SegmentedSwitch(
                segments = listOf(
                    Segment(ControlMode.DPAD, stringResource(R.string.mode_dpad)),
                    Segment(ControlMode.TOUCHPAD, stringResource(R.string.mode_touchpad)),
                ),
                selected = mode,
                onSelect = { mode = it },
                modifier = Modifier.width(184.dp),
            )
            RoundIconKey(
                icon = ImageVector.vectorResource(R.drawable.ic_keyboard),
                contentDescription = stringResource(R.string.btn_keyboard),
                onPress = onKeyboard,
                size = 40,
                tint = if (keyboardOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp).then(dim),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Rocker(
                label = stringResource(R.string.label_vol),
                upDescription = stringResource(R.string.btn_volume_up),
                downDescription = stringResource(R.string.btn_volume_down),
                onUp = { onCommand(RemoteCommand.VOLUME_UP) },
                onDown = { onCommand(RemoteCommand.VOLUME_DOWN) },
            )
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    RoundIconKey(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.btn_back),
                        onPress = { onCommand(RemoteCommand.BACK) },
                    )
                    RoundIconKey(
                        icon = Icons.Filled.Home,
                        contentDescription = stringResource(R.string.btn_home),
                        onPress = { onCommand(RemoteCommand.HOME) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    RoundIconKey(
                        icon = ImageVector.vectorResource(R.drawable.ic_volume_off),
                        contentDescription = stringResource(R.string.btn_mute),
                        onPress = { onCommand(RemoteCommand.MUTE) },
                    )
                    RoundIconKey(
                        icon = ImageVector.vectorResource(R.drawable.ic_play_pause),
                        contentDescription = stringResource(R.string.btn_play_pause),
                        onPress = actions.onPlayPause,
                    )
                }
            }
            Rocker(
                label = stringResource(R.string.label_ch),
                upDescription = stringResource(R.string.btn_channel_up),
                downDescription = stringResource(R.string.btn_channel_down),
                onUp = { onCommand(RemoteCommand.CHANNEL_UP) },
                onDown = { onCommand(RemoteCommand.CHANNEL_DOWN) },
            )
        }
    }
}

/** Small red LED that blinks each time a button reaches the TV, like on a real remote. */
@Composable
private fun TransmitLed(sendCount: Int) {
    val glow = remember { Animatable(0f) }
    LaunchedEffect(sendCount) {
        if (sendCount > 0) {
            glow.snapTo(1f)
            glow.animateTo(0f, tween(durationMillis = 250))
        }
    }
    Box(
        Modifier
            .size(8.dp)
            .background(Color(0xFFFF3B30).copy(alpha = 0.25f + 0.75f * glow.value), CircleShape)
    )
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun RemoteScreenPreview() {
    SamsungRemoteTheme(darkTheme = true) {
        RemoteScreen(
            state = RemoteUiState(
                irSupported = true,
                profiles = listOf(SamsungTvProfiles.samsungTv),
                selectedProfile = SamsungTvProfiles.samsungTv,
                wifi = TvConnectionState.Connected("192.168.0.103"),
                tvName = "Samsung Series (32)",
            ),
            actions = RemoteActions(),
        )
    }
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun RemoteScreenNoIrPreview() {
    SamsungRemoteTheme(darkTheme = false) {
        RemoteScreen(
            state = RemoteUiState(
                irSupported = false,
                profiles = listOf(SamsungTvProfiles.samsungTv),
                selectedProfile = SamsungTvProfiles.samsungTv,
            ),
            actions = RemoteActions(),
        )
    }
}
