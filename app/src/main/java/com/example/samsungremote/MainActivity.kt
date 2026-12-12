package com.example.samsungremote

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.example.samsungremote.ui.RemoteScreen
import com.example.samsungremote.ui.RemoteViewModel
import com.example.samsungremote.ui.theme.SamsungRemoteTheme

class MainActivity : ComponentActivity() {

    private val viewModel: RemoteViewModel by viewModels {
        val container = (application as RemoteApplication).container
        RemoteViewModel.factory(
            repository = container.remoteRepository,
            router = container.commandRouter,
            wifiRemote = container.wifiRemote,
            autoConnector = container.autoConnector,
            savedTvName = { container.connectionStore.tvName },
        )
    }

    /** Once local network access is granted, look for the TV again. */
    private val localNetworkPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) viewModel.onResume()
        }

    private var lastVolumeKeyAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SamsungRemoteTheme {
                RemoteScreen(viewModel)
            }
        }
        requestLocalNetworkAccessIfNeeded()
    }

    /**
     * From Android 17, apps that target it can't reach devices on the Wi-Fi network (the TV)
     * without this permission. Older systems, and builds that target an older version, skip it.
     */
    private fun requestLocalNetworkAccessIfNeeded() {
        if (Build.VERSION.SDK_INT < ANDROID_17 || applicationInfo.targetSdkVersion < ANDROID_17) return
        if (checkSelfPermission(ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            localNetworkPermission.launch(ACCESS_LOCAL_NETWORK)
        }
    }

    /** The phone's volume keys change the TV's volume while the remote can reach the TV. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val up = when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> true
            KeyEvent.KEYCODE_VOLUME_DOWN -> false
            else -> return super.onKeyDown(keyCode, event)
        }
        // A held key repeats every ~50 ms, faster than a TV takes volume steps.
        if (event.repeatCount == 0 || event.eventTime - lastVolumeKeyAt >= VOLUME_REPEAT_MS) {
            if (!viewModel.onVolumeKey(up)) return super.onKeyDown(keyCode, event)
            lastVolumeKeyAt = event.eventTime
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        val isVolumeKey = keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        return if (isVolumeKey && viewModel.uiState.value.canSend) true else super.onKeyUp(keyCode, event)
    }

    private companion object {
        const val ANDROID_17 = 37
        const val ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
        const val VOLUME_REPEAT_MS = 150L
    }
}
