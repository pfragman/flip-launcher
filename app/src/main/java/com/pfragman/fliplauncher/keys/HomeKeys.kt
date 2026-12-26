package com.pfragman.fliplauncher.keys

import android.content.Context
import android.content.SharedPreferences
import android.view.KeyEvent
import com.pfragman.fliplauncher.ui.MainPageFragment

/**
 * Keys with a meaning the user chose and the keypad, on home only. A key stays ours until its release, so the
 * page it opened does not get the rest of the press. Keys the phone answers itself do nothing here.
 */
class HomeKeys(
    private val context: Context,
    private val actions: KeyActionRunner,
    /** The home page while it is the page in use, else null. */
    private val homeInUse: () -> MainPageFragment?
) {
    private val presses = KeyPressTracker()
    private val store by lazy { KeyMappingStore(context).also { it.addListener(storeListener) } }
    private var cached: KeyMappings? = null

    /** A field, because the preferences hold their listeners only weakly. */
    private val storeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> cached = null }

    /** Another window took over, so the release of a held key will not come. */
    fun reset() = presses.reset()

    fun isPhoneKey(keyCode: Int): Boolean = store.isPhoneKey(keyCode)

    fun setAction(slot: KeySlot, action: KeyAction) = store.set(slot, action)

    /** Does what a tap on [keyCode] is set to; false when that is nothing. */
    fun tap(keyCode: Int): Boolean = mappings().actionFor(KeySlot(keyCode, KeyPress.TAP))?.let(actions::run) == true

    /** True when the event belongs to a key of ours and no view may see it. */
    fun onKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val owned = presses.owns(keyCode)
        if (event.action == KeyEvent.ACTION_UP) {
            val press = presses.onUp(keyCode)
            if (press != null && !event.isCanceled) run(KeySlot(keyCode, press))
            return owned
        }
        if (event.action != KeyEvent.ACTION_DOWN) {
            return false
        }
        if (event.repeatCount > 0) {
            presses.onDown(keyCode, event.repeatCount, waitsForHold = false)?.let { run(KeySlot(keyCode, it)) }
            return owned
        }
        val home = homeInUse() ?: return false
        val mappings = mappings()
        val types = KeyMappings.types(keyCode)
        if (!(mappings.isChanged(keyCode) || types) || home.needsKey(keyCode)) {
            return false
        }
        if (store.isPhoneKey(keyCode)) {
            return true
        }
        presses.onDown(keyCode, 0, mappings.waitsForHold(keyCode), tapsOnRelease = types)?.let { run(KeySlot(keyCode, it)) }
        return true
    }

    private fun run(slot: KeySlot) {
        if (homeInUse() != null) {
            mappings().actionFor(slot)?.let(actions::run)
        }
    }

    private fun mappings(): KeyMappings = cached ?: store.load().also { cached = it }
}
