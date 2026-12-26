package com.pfragman.fliplauncher.keepalive

import android.content.Context

/** Which apps the user wants kept alive, how often they may be restarted, and when each last was. */
class KeepAliveStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Copied: the set SharedPreferences returns must not be kept or changed.
    fun packages(): Set<String> = prefs.getStringSet(PACKAGES, null).orEmpty().toSet()

    fun add(packageName: String) = prefs.edit().putStringSet(PACKAGES, packages() + packageName).apply()

    fun remove(packageName: String) {
        prefs.edit().putStringSet(PACKAGES, packages() - packageName).remove(RESTARTED + packageName).remove(BLOCKED + packageName).apply()
    }

    fun gapMinutes(): Int {
        return prefs.getInt(GAP, KeepAlivePolicy.RIGHT_AWAY).takeIf { it in KeepAlivePolicy.GAP_CHOICES } ?: KeepAlivePolicy.RIGHT_AWAY
    }

    fun setGapMinutes(minutes: Int) = prefs.edit().putInt(GAP, minutes).apply()

    /** Clock time of the last restart, or null when the app never needed one. */
    fun lastRestart(packageName: String): Long? = prefs.getLong(RESTARTED + packageName, 0L).takeIf { it > 0L }

    fun setLastRestart(packageName: String, timeMs: Long) = prefs.edit().putLong(RESTARTED + packageName, timeMs).apply()

    /** True when the phone did not let the launcher start this app; over as soon as the app runs again. */
    fun isBlocked(packageName: String): Boolean = prefs.getBoolean(BLOCKED + packageName, false)

    fun setBlocked(packageName: String, blocked: Boolean) {
        prefs.edit().apply { if (blocked) putBoolean(BLOCKED + packageName, true) else remove(BLOCKED + packageName) }.apply()
    }

    fun clear() = prefs.edit().clear().apply()

    private companion object {
        const val PREFS_NAME = "keep_alive"
        const val PACKAGES = "packages"
        const val GAP = "gap_minutes"
        const val RESTARTED = "restarted_"
        const val BLOCKED = "blocked_"
    }
}
