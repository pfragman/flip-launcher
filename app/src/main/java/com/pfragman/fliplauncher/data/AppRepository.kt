package com.pfragman.fliplauncher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import java.util.Locale

class AppRepository {

    /**
     * The launchable apps, sorted by label. Kept for the whole process and rebuilt only after an app
     * or language change: reading every label opens every app's resources, so pages no longer redo it per visit.
     * A caller that arrives while another thread is loading waits for that load instead of starting a second one.
     */
    fun getLaunchableApps(context: Context): List<LaunchableApp> {
        AppChanges.watch(context)
        cachedApps?.let { return it }
        synchronized(loadLock) {
            cachedApps?.let { return it }
            val generation = cacheGeneration
            val apps = loadLaunchableApps(context.packageManager)
            if (generation == cacheGeneration) {
                cachedApps = apps
            }
            return apps
        }
    }

    private fun loadLaunchableApps(packageManager: PackageManager): List<LaunchableApp> {
        return queryLauncherActivities(packageManager)
            .mapNotNull { activityToAppModel(it, packageManager) }
            .distinctBy { it.componentKey }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    private fun queryLauncherActivities(packageManager: PackageManager): List<ResolveInfo> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, 0)
        }
    }

    private fun activityToAppModel(
        resolveInfo: ResolveInfo,
        packageManager: PackageManager
    ): LaunchableApp? {
        val activityInfo = resolveInfo.activityInfo ?: return null
        val label = resolveInfo.loadLabelSafe(packageManager).ifEmpty { activityInfo.packageName }

        return LaunchableApp(
            label = label,
            packageName = activityInfo.packageName,
            className = activityInfo.name
        )
    }

    private fun ResolveInfo.loadLabelSafe(packageManager: PackageManager): String {
        return runCatching { loadLabel(packageManager).toString() }
            .getOrDefault("")
    }

    companion object {
        private val loadLock = Any()

        @Volatile
        private var cachedApps: List<LaunchableApp>? = null

        @Volatile
        private var cacheGeneration = 0

        init {
            AppChanges.addListener {
                cacheGeneration++
                cachedApps = null
            }
        }
    }
}
