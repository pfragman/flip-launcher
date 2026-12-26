package com.pfragman.fliplauncher.keys

import android.os.SystemClock
import android.view.KeyEvent

/**
 * Waits for the next key the user presses, and notices when the phone answers that key itself:
 * either it never arrives and another screen comes up instead, or it arrives and another screen
 * comes up right after. That works on any phone, without knowing which keys its maker reserved.
 */
class KeyLearner {
    /** [onKey] gets the key, or null when Back cancelled. [onPhoneReacted] gets null when the key never arrived. */
    private class Request(val onKey: (Int?) -> Unit, val onPhoneReacted: ((Int?) -> Unit)?)
    private class Learned(val keyCode: Int, val atMs: Long, val onPhoneReacted: (Int?) -> Unit)

    private var request: Request? = null
    private var learned: Learned? = null
    private var swallowUpKeyCode: Int? = null

    /** The last key is still watched while the next one is asked for: the phone may answer it a moment later. */
    fun start(onPhoneReacted: ((Int?) -> Unit)?, onKey: (Int?) -> Unit) {
        request = Request(onKey, onPhoneReacted)
    }

    fun cancel() {
        learned = null
        val waiting = request ?: return
        request = null
        waiting.onKey(null)
    }

    /** True while a key is asked for, or while the phone may still answer the last one itself. */
    fun isBusy(): Boolean = request != null || learned.let { it != null && SystemClock.uptimeMillis() - it.atMs < REACTION_MS }

    /** Asks for no key any more, but still watches the last one: the phone may answer it a moment later. */
    fun stopWaiting() {
        request = null
    }

    /** True when the event belongs to learning and nothing else may see it. */
    fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP && event.keyCode == swallowUpKeyCode) {
            swallowUpKeyCode = null
            return true
        }
        val waiting = request ?: return false
        // A key still held from before was not pressed for this request.
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) {
            return true
        }
        request = null
        swallowUpKeyCode = event.keyCode
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            waiting.onKey(null)
            return true
        }
        learned = waiting.onPhoneReacted?.let { Learned(event.keyCode, SystemClock.uptimeMillis(), it) }
        waiting.onKey(event.keyCode)
        return true
    }

    /** Something without a screen of its own, such as the notification panel, came up while waiting. */
    fun onFocusLost() {
        if (request != null) onCovered()
    }

    /** Another screen covers ours, and nothing in the launcher asked for it. */
    fun onCovered() {
        val waiting = request
        val last = learned
        request = null
        learned = null
        if (last != null && SystemClock.uptimeMillis() - last.atMs < REACTION_MS) {
            last.onPhoneReacted(last.keyCode)
        } else if (waiting != null) {
            if (waiting.onPhoneReacted != null) waiting.onPhoneReacted.invoke(null) else waiting.onKey(null)
        }
    }

    private companion object {
        /** From the press: long enough for a slow release, short enough not to blame the key before. */
        const val REACTION_MS = 1500L
    }
}
