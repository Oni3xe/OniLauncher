package com.oni3xe.cybrlauncher

import android.app.Application

/** Process start: the one-time fresh-install defaults run before any screen or the provider writes prefs. */
class CybrApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.applyFreshInstallDefaults(this)
    }
}
