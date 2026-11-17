package com.nowpulse.app

import android.app.Application
import com.nowpulse.app.di.AppContainer

class NowPulseApp : Application() {
    val container: AppContainer by lazy { AppContainer.get(this) }

    override fun onCreate() {
        super.onCreate()
        // Force container creation (initialises channels, engines and state wiring).
        container
    }
}