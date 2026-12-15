package com.ashwath.ffl

import android.app.Application
import com.ashwath.ffl.notifications.Channels
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class FflApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Channels.create(this)
    }
}
