package com.pfragman.fliplauncher.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Tells the process-wide app list and icon caches when an app is installed, updated, removed or
 * enabled, or when the language changes. Listeners get the package name, or null for "everything".
 */
object AppChanges {
    private val listeners = CopyOnWriteArrayList<(String?) -> Unit>()

    @Volatile
    private var watching = false

    fun addListener(listener: (String?) -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: (String?) -> Unit) {
        listeners.remove(listener)
    }

    /** Starts listening the first time any cache is used; the receiver lives as long as the process. */
    fun watch(context: Context) {
        if (watching) {
            return
        }
        synchronized(this) {
            if (watching) {
                return
            }
            val appContext = context.applicationContext
            val packages = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
            ContextCompat.registerReceiver(appContext, receiver, packages, ContextCompat.RECEIVER_EXPORTED)
            ContextCompat.registerReceiver(
                appContext, receiver, IntentFilter(Intent.ACTION_LOCALE_CHANGED), ContextCompat.RECEIVER_EXPORTED
            )
            watching = true
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val packageName = if (intent?.action == Intent.ACTION_LOCALE_CHANGED) null else intent?.data?.schemeSpecificPart
            listeners.forEach { it(packageName) }
        }
    }
}
