package com.pfragman.fliplauncher.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.Process
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.AppChanges
import com.pfragman.fliplauncher.data.AppRepository
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.icons.IconPacks
import java.util.concurrent.Executors

/**
 * Loads the app list, and the icons of its first screen, on a background thread when the launcher
 * starts and again after an app is installed or updated, so the first open of the app list does not
 * wait for them. It fills the same caches that first open would fill, so it adds no memory beyond that.
 */
object AppListWarmUp {
    /** About one screen of rows on the phone; the rest are loaded once the list is opened, as before. */
    private const val FIRST_SCREEN_ROWS = 12

    /** An update sends several broadcasts in a row; wait for them to settle before reloading. */
    private const val AFTER_CHANGE_DELAY_MS = 2_000L

    private val executor = Executors.newSingleThreadExecutor { task ->
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            task.run()
        }, "app-list-warm-up")
    }
    private val mainHandler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private val warmAgain = Runnable { appContext?.let(::submit) }

    /** Called from the main thread whenever the launcher activity is created; cheap once the caches are full. */
    fun start(context: Context) {
        val app = appContext ?: context.applicationContext.also {
            appContext = it
            // Posting puts the reload after every cache has dropped what the change made stale.
            AppChanges.addListener {
                mainHandler.removeCallbacks(warmAgain)
                mainHandler.postDelayed(warmAgain, AFTER_CHANGE_DELAY_MS)
            }
        }
        submit(app)
    }

    private fun submit(context: Context) {
        executor.execute {
            val apps = AppRepository().getLaunchableApps(context)
            // Also reads the icon pack in use here, off the main thread, through the first icons below.
            IconPacks.installed(context)
            if (SettingsRepository(context).getAppDrawerShowIcons()) {
                val size = context.resources.getDimensionPixelSize(R.dimen.list_icon_size)
                AppIconCache.prefetch(context, apps.take(FIRST_SCREEN_ROWS), size)
            }
        }
    }
}
