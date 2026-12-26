package com.pfragman.fliplauncher.keys

/**
 * Tells a tap from a hold. A key with nothing to do on hold taps on the way down, so it feels
 * immediate; one with a hold action taps on release, or holds at the first repeat, which the
 * phone sends after its own long-press time.
 */
class KeyPressTracker {
    private var waiting: Int? = null
    private var handled: Int? = null

    /** The press that just completed, or null while there is nothing to do yet. */
    fun onDown(keyCode: Int, repeatCount: Int, waitsForHold: Boolean): KeyPress? {
        if (repeatCount == 0) {
            waiting = keyCode.takeIf { waitsForHold }
            handled = keyCode
            return if (waitsForHold) null else KeyPress.TAP
        }
        if (waiting != keyCode) {
            return null
        }
        waiting = null
        return KeyPress.HOLD
    }

    fun onUp(keyCode: Int): KeyPress? {
        val tapped = waiting == keyCode
        waiting = null
        handled = null
        return if (tapped) KeyPress.TAP else null
    }

    /** True from a key's press to its release, so a page it opened does not see the rest of the press. */
    fun owns(keyCode: Int): Boolean = handled == keyCode

    /** Another window took over; the release will not arrive here. */
    fun reset() {
        waiting = null
        handled = null
    }
}
