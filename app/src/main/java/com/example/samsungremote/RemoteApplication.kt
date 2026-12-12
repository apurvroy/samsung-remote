package com.example.samsungremote

import android.app.Application

class RemoteApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
