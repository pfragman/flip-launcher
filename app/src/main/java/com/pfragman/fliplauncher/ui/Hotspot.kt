package com.pfragman.fliplauncher.ui

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log

/**
 * Switches the Wi-Fi hotspot through Android's own tethering call. The SDK leaves the call out, but
 * it is the same on every brand and Android lets an app with "Modify system settings" use it.
 * Carriers that check hotspot plans, and some newer Android versions, still refuse it, so callers
 * need the phone's hotspot page as a fallback.
 */
object Hotspot {
    /** Sticky, so the last state can be read at any time without asking the Wi-Fi service. */
    const val ACTION_STATE_CHANGED = "android.net.wifi.WIFI_AP_STATE_CHANGED"
    private const val EXTRA_STATE = "wifi_state"
    private const val STATE_DISABLED = 11
    private const val STATE_ENABLING = 12
    private const val STATE_ENABLED = 13

    private const val TETHERING_WIFI = 0
    private const val TAG = "Hotspot"

    /** True from the moment the hotspot starts switching on. */
    fun isOn(context: Context): Boolean {
        val last = context.applicationContext.registerReceiver(null, IntentFilter(ACTION_STATE_CHANGED))
        return isOn(last?.getIntExtra(EXTRA_STATE, STATE_DISABLED) ?: STATE_DISABLED)
    }

    internal fun isOn(state: Int): Boolean = state == STATE_ENABLING || state == STATE_ENABLED

    fun isAllowed(context: Context): Boolean = Settings.System.canWrite(context)

    /** Uses the name and password saved in the phone's hotspot settings. The callbacks run on the main thread. */
    fun start(context: Context, onStarted: () -> Unit = {}, onFailed: () -> Unit) {
        try {
            ConnectivityManager::class.java.getMethod(
                "startTethering",
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                HotspotStartCallback::class.java.superclass,
                Handler::class.java
            ).invoke(
                connectivity(context),
                TETHERING_WIFI,
                true,
                HotspotStartCallback(onStarted, onFailed),
                Handler(Looper.getMainLooper())
            )
        } catch (e: ReflectiveOperationException) {
            Log.w(TAG, "This phone does not let the launcher start the hotspot", e)
            onFailed()
        } catch (e: LinkageError) {
            Log.w(TAG, "This Android version has no such hotspot call", e)
            onFailed()
        }
    }

    /** False when the phone refused. */
    fun stop(context: Context): Boolean = try {
        ConnectivityManager::class.java.getMethod("stopTethering", Int::class.javaPrimitiveType)
            .invoke(connectivity(context), TETHERING_WIFI)
        true
    } catch (e: ReflectiveOperationException) {
        Log.w(TAG, "This phone does not let the launcher stop the hotspot", e)
        false
    }

    private fun connectivity(context: Context): ConnectivityManager =
        context.applicationContext.getSystemService(ConnectivityManager::class.java)
}
