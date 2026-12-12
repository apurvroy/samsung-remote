package com.example.samsungremote

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.runBlocking

/**
 * Debug builds only. Sends a remote key to the connected TV from a computer:
 *
 *     adb shell am broadcast -n com.example.samsungremote/.DebugTvReceiver \
 *         -a com.example.samsungremote.DEBUG_TV --es key KEY_HOME
 *
 * The TV's replies appear in `adb logcat -s SamsungTv`.
 */
class DebugTvReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val remote = (context.applicationContext as RemoteApplication).container.wifiRemote
        val result = runBlocking {
            remote.ensureConnected()
            intent.getStringExtra("key")?.let { remote.sendKey(it) }
        }
        Log.i("SamsungTv", "debug send: $result")
    }
}
