package com.pfragman.fliplauncher.keepalive

import android.accounts.AccountManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo

/**
 * The way into an app that shows nothing on the screen: a service that does one of Android's own
 * standard jobs, open to every app. A connection to it starts the app and tells when it dies.
 *
 * Asking for an app's data starts it too, even where the phone barred it after a crash. That must not
 * be used: some phones (MediaTek) then swallow the app's alarms, and Android waits for those awake until
 * the phone is restarted.
 */
object BackgroundEntry {
    private val STANDARD_JOBS = listOf(
        "android.content.SyncAdapter",
        AccountManager.ACTION_AUTHENTICATOR_INTENT,
        "android.media.browse.MediaBrowserService"
    )

    /** Null when the app offers no such service, so it can only be started by opening it. */
    fun find(context: Context, packageName: String): Intent? {
        return STANDARD_JOBS.firstNotNullOfOrNull { job ->
            val intent = Intent(job).setPackage(packageName)
            context.packageManager.queryIntentServices(intent, 0)
                .mapNotNull { it.serviceInfo }
                .firstOrNull(::isOpen)
                ?.let { intent.setComponent(ComponentName(it.packageName, it.name)) }
        }
    }

    /** A service that runs in a process of its own would not bring up the app's main one. */
    private fun isOpen(service: ServiceInfo): Boolean {
        return service.exported && service.permission == null && service.processName == service.applicationInfo.processName
    }
}
