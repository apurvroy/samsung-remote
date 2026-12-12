package com.example.samsungremote.profile

/** Every logical button the remote UI can press, independent of TV brand. */
enum class RemoteCommand {
    POWER,
    VOLUME_UP,
    VOLUME_DOWN,
    MUTE,
    CHANNEL_UP,
    CHANNEL_DOWN,
    UP,
    DOWN,
    LEFT,
    RIGHT,
    OK,
    BACK,
    HOME,
    MENU,
    INPUT,
    INFO,
    GUIDE,
    EXIT,
    PREVIOUS_CHANNEL,
    PLAY,
    PAUSE,
    REWIND,
    FAST_FORWARD,
    DIGIT_0,
    DIGIT_1,
    DIGIT_2,
    DIGIT_3,
    DIGIT_4,
    DIGIT_5,
    DIGIT_6,
    DIGIT_7,
    DIGIT_8,
    DIGIT_9;

    companion object {
        fun digit(n: Int): RemoteCommand {
            require(n in 0..9) { "digit must be 0..9, was $n" }
            return entries[DIGIT_0.ordinal + n]
        }
    }
}
