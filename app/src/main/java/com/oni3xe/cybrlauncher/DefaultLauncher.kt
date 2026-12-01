package com.oni3xe.cybrlauncher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

/** Whether OniLauncher is the home app, and the system page where the user picks one. */
object DefaultLauncher {

    fun isDefault(ctx: Context): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return ctx.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == ctx.packageName
    }

    /**
     * Opens Android's "default home app" page. With [fallbackToSettings], a phone without that page
     * opens the main Settings screen instead; otherwise nothing happens.
     */
    fun openHomeSettings(ctx: Context, fallbackToSettings: Boolean = false) {
        try { ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
        catch (_: Exception) {
            if (fallbackToSettings) try { ctx.startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Exception) {}
        }
    }
}
