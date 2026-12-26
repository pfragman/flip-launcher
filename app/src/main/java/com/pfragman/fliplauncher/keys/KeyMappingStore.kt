package com.pfragman.fliplauncher.keys

import android.content.Context
import android.content.SharedPreferences

/** Keeps what the user chose for each key, what they call it, and what was learned by pressing it. */
class KeyMappingStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): KeyMappings {
        val chosen = mutableMapOf<KeySlot, KeyAction>()
        prefs.all.forEach { (key, value) ->
            val slot = slotOf(key) ?: return@forEach
            KeyAction.decode(value as? String)?.let { chosen[slot] = it }
        }
        return KeyMappings(chosen)
    }

    fun set(slot: KeySlot, action: KeyAction?) {
        val text = action?.let(KeyAction::encode)
        prefs.edit().apply { if (text == null) remove(keyOf(slot)) else putString(keyOf(slot), text) }.apply()
    }

    /** Back to the built-in meanings; names and what was learned about the keys stay. */
    fun resetActions() = removeAll { slotOf(it) != null }

    /** Null while the key keeps its standard name. */
    fun nameOf(keyCode: Int): String? = prefs.getString(NAME + keyCode, null)

    fun setName(keyCode: Int, name: String?) = prefs.edit().putString(NAME + keyCode, name).apply()

    /** The keys the user pressed while the Keys page asked for one. */
    fun pressedKeys(): Set<Int> = prefs.all.keys.mapNotNull { it.codeAfter(PHONE) }.toSet()

    /** True when the phone answers this key itself, so the launcher must leave it alone. */
    fun isPhoneKey(keyCode: Int): Boolean = prefs.getBoolean(PHONE + keyCode, KeyCatalog.isKeptByAndroid(keyCode))

    fun setPhoneKey(keyCode: Int, phoneKey: Boolean) = prefs.edit().putBoolean(PHONE + keyCode, phoneKey).apply()

    /** The button check goes on where it was if the phone drops the launcher halfway. */
    fun isSeen(keyCode: Int): Boolean = prefs.contains(SEEN + keyCode)

    fun setSeen(keyCode: Int) = prefs.edit().putBoolean(SEEN + keyCode, true).apply()

    fun isCheckDone(): Boolean = prefs.getBoolean(CHECK_DONE, false)

    fun setCheckDone() = prefs.edit().putBoolean(CHECK_DONE, true).apply()

    fun restartCheck() = removeAll { it.startsWith(SEEN) }

    /** The one key of this phone that Android never hands to apps, so a press that never arrives was probably it. */
    fun keyKeptByAndroid(present: Set<Int>): Int? = KeyCatalog.listed(present, emptySet()).firstOrNull(KeyCatalog::isKeptByAndroid)

    fun clear() = removeAll { true }

    fun addListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = prefs.registerOnSharedPreferenceChangeListener(listener)

    private fun removeAll(matching: (String) -> Boolean) {
        val editor = prefs.edit()
        prefs.all.keys.filter(matching).forEach(editor::remove)
        editor.apply()
    }

    private fun keyOf(slot: KeySlot): String = (if (slot.press == KeyPress.TAP) TAP else HOLD) + slot.keyCode

    private fun slotOf(key: String): KeySlot? {
        return key.codeAfter(TAP)?.let { KeySlot(it, KeyPress.TAP) } ?: key.codeAfter(HOLD)?.let { KeySlot(it, KeyPress.HOLD) }
    }

    private fun String.codeAfter(prefix: String): Int? = if (startsWith(prefix)) removePrefix(prefix).toIntOrNull() else null

    private companion object {
        const val PREFS_NAME = "key_mappings"
        const val TAP = "tap_"
        const val HOLD = "hold_"
        const val NAME = "name_"
        const val PHONE = "phone_"
        const val SEEN = "seen_"
        const val CHECK_DONE = "check_done"
    }
}
