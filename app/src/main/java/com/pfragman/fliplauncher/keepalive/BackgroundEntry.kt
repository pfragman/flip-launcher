package com.pfragman.fliplauncher.keepalive

import android.accounts.AccountManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ComponentInfo
import android.content.pm.PackageManager

/**
 * The ways into an app that show nothing on the screen, both open to every app.
 *
 * [service] does one of Android's own standard jobs. A connection to it starts the app and tells when
 * it dies. [provider] shares some of the app's data. Asking for it starts the app too, also on phones
 * that refuse to start the services of an app that crashed; not every app has one.
 */
class BackgroundEntry private constructor(val service: Intent, val provider: String?) {

    companion object {
        private val STANDARD_JOBS = listOf(
            "android.content.SyncAdapter",
            AccountManager.ACTION_AUTHENTICATOR_INTENT,
            "android.media.browse.MediaBrowserService"
        )

        /** Null when the app offers no such service, so it can only be started by opening it. */
        fun find(context: Context, packageName: String): BackgroundEntry? {
            val service = findService(context.packageManager, packageName) ?: return null
            return BackgroundEntry(service, findProvider(context.packageManager, packageName))
        }

        private fun findService(packages: PackageManager, packageName: String): Intent? {
            return STANDARD_JOBS.firstNotNullOfOrNull { job ->
                val intent = Intent(job).setPackage(packageName)
                packages.queryIntentServices(intent, 0)
                    .mapNotNull { it.serviceInfo }
                    .firstOrNull { isOpen(it, it.processName) && it.permission == null }
                    ?.let { intent.setComponent(ComponentName(it.packageName, it.name)) }
            }
        }

        private fun findProvider(packages: PackageManager, packageName: String): String? {
            val info = runCatching { packages.getPackageInfo(packageName, PackageManager.GET_PROVIDERS) }.getOrNull()
            return info?.providers.orEmpty()
                .firstOrNull { isOpen(it, it.processName) && it.readPermission == null && !it.authority.isNullOrEmpty() }
                ?.authority?.substringBefore(';')
        }

        /** A part that runs in a process of its own would not bring up the app's main one. */
        private fun isOpen(part: ComponentInfo, processName: String?): Boolean {
            return part.exported && processName == part.applicationInfo.processName
        }
    }
}
