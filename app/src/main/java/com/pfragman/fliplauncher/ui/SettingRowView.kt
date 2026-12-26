package com.pfragman.fliplauncher.ui

import android.content.Context
import android.graphics.Rect
import android.text.TextUtils
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.pfragman.fliplauncher.R

/** A D-pad focusable settings row with a title and an optional value line. */
class SettingRowView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val titleView: TextView
    private val valueView: TextView
    private val valueScroll: ScrollingText

    init {
        orientation = VERTICAL
        isFocusable = true
        isFocusableInTouchMode = false
        isClickable = true
        setBackgroundResource(R.drawable.focusable_row_background)
        val horizontal = resources.getDimensionPixelSize(R.dimen.setting_row_padding_horizontal)
        val vertical = resources.getDimensionPixelSize(R.dimen.setting_row_padding_vertical)
        setPadding(horizontal, vertical, horizontal, vertical)

        inflate(context, R.layout.view_setting_row, this)
        titleView = findViewById(R.id.setting_row_title)
        valueView = findViewById(R.id.setting_row_value)
        valueScroll = ScrollingText(valueView, TextUtils.TruncateAt.MIDDLE)
        readAttributes(attrs)
    }

    private fun readAttributes(attrs: AttributeSet?) {
        val typed = context.obtainStyledAttributes(attrs, R.styleable.SettingRowView)
        try {
            titleView.text = typed.getString(R.styleable.SettingRowView_settingTitle)
        } finally {
            typed.recycle()
        }
    }

    /** Acts on key down so the matching key up, which lands on whatever has focus next, does nothing. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val isCenter = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
        if (isCenter && event.repeatCount == 0) {
            performClick()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        valueScroll.update(gainFocus)
    }

    /** The popup over this row closed: Android would scroll again at once. */
    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus && isFocused) {
            valueScroll.update(true)
        }
    }

    fun setTitle(text: CharSequence) {
        titleView.text = text
    }

    fun setValue(text: CharSequence?) {
        valueView.text = text
        valueScroll.update(isFocused)
        valueView.visibility = if (text.isNullOrEmpty()) View.GONE else View.VISIBLE
    }
}
