package com.pfragman.fliplauncher.setup

import android.content.Context

/**
 * Where the setup is, so it goes on from the same screen after the phone was closed or restarted.
 * Kept out of backups (backup_rules.xml): another phone has other keys and needs its own setup.
 */
class SetupStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Null when setup is finished. It starts by itself on a fresh install only, never after an update. */
    fun stage(): SetupStage? {
        if (!prefs.contains(STAGE)) {
            if (isFreshInstall()) start() else finish()
        }
        val name = prefs.getString(STAGE, null)
        return SetupStage.entries.firstOrNull { it.name == name }
    }

    fun start() = prefs.edit().clear().putString(STAGE, SetupStage.WELCOME.name).apply()

    fun goTo(stage: SetupStage) = prefs.edit().putString(STAGE, stage.name).apply()

    fun finish() = prefs.edit().clear().putString(STAGE, FINISHED).apply()

    /** The keys of the map whose place the user has looked at. */
    fun seenKeys(): Set<Int> = prefs.all.keys.filter { it.startsWith(SEEN) }.mapNotNull { it.removePrefix(SEEN).toIntOrNull() }.toSet()

    fun setSeen(keyCode: Int) = prefs.edit().putBoolean(SEEN + keyCode, true).apply()

    /** How often the user pressed something else than the middle key on the first screen. */
    fun wrongPresses(): Int = prefs.getInt(WRONG_PRESSES, 0)

    /** Counts one more and gives the new number. */
    fun addWrongPress(): Int = (wrongPresses() + 1).also { prefs.edit().putInt(WRONG_PRESSES, it).apply() }

    /** Kept here, so closing the phone does not end the wait; null while nobody has to wait. */
    fun waitUntilMs(): Long? = prefs.getLong(WAIT_UNTIL, 0L).takeIf { it != 0L }

    fun setWaitUntil(timeMs: Long?) = prefs.edit().apply { if (timeMs == null) remove(WAIT_UNTIL) else putLong(WAIT_UNTIL, timeMs) }.apply()

    private fun isFreshInstall(): Boolean = runCatching {
        val info = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        info.firstInstallTime == info.lastUpdateTime
    }.getOrDefault(false)

    private companion object {
        const val PREFS_NAME = "setup_wizard"
        const val STAGE = "stage"
        const val SEEN = "seen_"
        const val WAIT_UNTIL = "wait_until"
        const val WRONG_PRESSES = "wrong_presses"
        const val FINISHED = "finished"
    }
}
