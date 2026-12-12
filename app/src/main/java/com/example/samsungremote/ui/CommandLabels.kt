package com.example.samsungremote.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.samsungremote.R
import com.example.samsungremote.profile.RemoteCommand
import com.example.samsungremote.profile.RemoteCommand.*

@Composable
fun RemoteCommand.label(): String = when (this) {
    POWER -> stringResource(R.string.btn_power)
    VOLUME_UP -> stringResource(R.string.btn_volume_up)
    VOLUME_DOWN -> stringResource(R.string.btn_volume_down)
    MUTE -> stringResource(R.string.btn_mute)
    CHANNEL_UP -> stringResource(R.string.btn_channel_up)
    CHANNEL_DOWN -> stringResource(R.string.btn_channel_down)
    UP -> stringResource(R.string.btn_up)
    DOWN -> stringResource(R.string.btn_down)
    LEFT -> stringResource(R.string.btn_left)
    RIGHT -> stringResource(R.string.btn_right)
    OK -> stringResource(R.string.btn_ok)
    BACK -> stringResource(R.string.btn_back)
    HOME -> stringResource(R.string.btn_home)
    MENU -> stringResource(R.string.btn_menu)
    INPUT -> stringResource(R.string.btn_input)
    INFO -> stringResource(R.string.btn_info)
    GUIDE -> stringResource(R.string.btn_guide)
    EXIT -> stringResource(R.string.btn_exit)
    PREVIOUS_CHANNEL -> stringResource(R.string.btn_previous_channel)
    PLAY -> stringResource(R.string.btn_play)
    PAUSE -> stringResource(R.string.btn_pause)
    REWIND -> stringResource(R.string.btn_rewind)
    FAST_FORWARD -> stringResource(R.string.btn_fast_forward)
    DIGIT_0, DIGIT_1, DIGIT_2, DIGIT_3, DIGIT_4,
    DIGIT_5, DIGIT_6, DIGIT_7, DIGIT_8, DIGIT_9 ->
        stringResource(R.string.btn_digit, ordinal - DIGIT_0.ordinal)
}
