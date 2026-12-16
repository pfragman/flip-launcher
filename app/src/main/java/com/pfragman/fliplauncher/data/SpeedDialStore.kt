package com.pfragman.fliplauncher.data

import android.content.Context
import com.pfragman.fliplauncher.calls.SpeedDial
import com.pfragman.fliplauncher.calls.SpeedDialEntry

/**
 * Keeps the call favorites. The name and number are copied when a contact is picked, so the
 * launcher never needs to read the phone book itself.
 */
class SpeedDialStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): List<SpeedDialEntry?> = List(SpeedDial.SLOTS) { slot ->
        val number = prefs.getString(key(slot, NUMBER), null)?.takeIf { it.isNotEmpty() } ?: return@List null
        SpeedDialEntry(prefs.getString(key(slot, NAME), null) ?: number, number, prefs.getString(key(slot, LABEL), null))
    }

    fun save(slots: List<SpeedDialEntry?>) {
        val editor = prefs.edit().clear()
        slots.take(SpeedDial.SLOTS).forEachIndexed { slot, entry ->
            if (entry != null) {
                editor.putString(key(slot, NAME), entry.name)
                    .putString(key(slot, NUMBER), entry.number)
                    .putString(key(slot, LABEL), entry.label)
            }
        }
        editor.apply()
    }

    private fun key(slot: Int, field: String) = "slot_${slot}_$field"

    private companion object {
        const val PREFS_NAME = "speed_dial"
        const val NAME = "name"
        const val NUMBER = "number"
        const val LABEL = "label"
    }
}
