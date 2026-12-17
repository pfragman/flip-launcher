package com.pfragman.fliplauncher.wallpaper

import android.os.Process
import java.util.concurrent.Executors

/**
 * One low-priority thread for all wallpaper work. Jobs run in order, so two of them never write
 * the wallpaper at once, and Android keeps the thread off the CPU time the screen and other apps need.
 */
object WallpaperWorker {
    private val executor = Executors.newSingleThreadExecutor { job ->
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            job.run()
        }, "wallpaper").apply { isDaemon = true }
    }

    fun execute(job: () -> Unit) {
        executor.execute(job)
    }
}
