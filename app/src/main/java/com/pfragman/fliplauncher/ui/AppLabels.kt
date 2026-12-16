package com.pfragman.fliplauncher.ui

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.pfragman.fliplauncher.notifications.CallNotificationDetector

/** App names for call and notification rows, cached for the page's life; unknown apps get a readable package name. */
class AppLabels(context: Context) {
    private val packageManager = context.applicationContext.packageManager
    private val cache = HashMap<String, String>()

    fun labelFor(packageName: String): String = cache.getOrPut(packageName) { resolve(packageName) }

    private fun resolve(packageName: String): String {
        val installedLabel = runCatching { loadInstalledLabel(packageName) }.getOrNull()
        return installedLabel?.takeIf { it.isNotBlank() } ?: CallNotificationDetector.friendlyAppLabel(packageName)
    }

    private fun loadInstalledLabel(packageName: String): String {
        val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(packageName, 0)
        }
        return packageManager.getApplicationLabel(appInfo).toString()
    }
}
