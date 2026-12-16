package com.pfragman.fliplauncher.ui

import android.content.Context
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.ViewConfiguration
import androidx.appcompat.widget.AppCompatImageView

/**
 * A round quick settings tile. A center press runs the press action when the key comes up; holding
 * center runs the hold action once, after the long-press delay or on the key's long-press repeat,
 * whichever comes first, and the release then does nothing. Touch works too: tap and long-tap.
 */
class QuickTileView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatImageView(context, attrs) {

    private var onPress: () -> Unit = {}
    private var onHold: () -> Unit = {}
    private var pressStarted = false
    private var holdFired = false
    private val holdAfterDelay = Runnable { fireHold() }

    fun bind(onPress: () -> Unit, onHold: () -> Unit) {
        this.onPress = onPress
        this.onHold = onHold
        setOnClickListener { onPress() }
        setOnLongClickListener {
            onHold()
            true
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!isCenter(keyCode)) {
            return super.onKeyDown(keyCode, event)
        }
        if (event.repeatCount == 0) {
            pressStarted = true
            holdFired = false
            isPressed = true
            postDelayed(holdAfterDelay, ViewConfiguration.getLongPressTimeout().toLong())
        } else if (event.isLongPress) {
            fireHold()
        }
        return true
    }

    /** Only a press that started on this tile counts, so the release of a key pressed elsewhere does nothing. */
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (!isCenter(keyCode)) {
            return super.onKeyUp(keyCode, event)
        }
        val wasPress = pressStarted && !holdFired && !event.isCanceled
        reset()
        if (wasPress) {
            onPress()
        }
        return true
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) {
            reset()
        }
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: android.graphics.Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        if (!gainFocus) {
            reset()
        }
    }

    override fun onDetachedFromWindow() {
        reset()
        super.onDetachedFromWindow()
    }

    private fun fireHold() {
        if (!pressStarted || holdFired) {
            return
        }
        holdFired = true
        removeCallbacks(holdAfterDelay)
        isPressed = false
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onHold()
    }

    private fun reset() {
        removeCallbacks(holdAfterDelay)
        pressStarted = false
        isPressed = false
    }

    private fun isCenter(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
}
