package com.hamondev.comput

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class ComputApp : Application() {

    override fun onCreate() {
        super.onCreate()
        prefs = Preferences(this)
        appLock = AppLock(this)
        // Fresh Shevery-API: pull the binder, observe permission results and
        // keep the connection state in sync for the whole process.
        SheveryBridge.init(this)
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_SESSION,
                    getString(R.string.comput_local),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    companion object {
        const val CHANNEL_SESSION = "comput_session"

        @Volatile
        lateinit var prefs: Preferences
            private set

        @Volatile
        lateinit var appLock: AppLock
            private set
    }
}
