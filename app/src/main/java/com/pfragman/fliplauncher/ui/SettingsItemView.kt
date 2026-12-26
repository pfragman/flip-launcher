package com.pfragman.fliplauncher.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.text.TextUtils
import android.util.AttributeSet
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.icons.IconBitmaps

/**
 * One line of the Settings page, drawn straight on the wallpaper: the name on the left and the
 * current value, or a checkbox, on the right. The focused line gets a light bar and dark text.
 * A line with steps also changes with LEFT and RIGHT, and shows arrows around its value to say so.
 */
class SettingsItemView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val iconView: ImageView
    private val titleView: TextView
    private val valueView: TextView
    private val titleScroll: ScrollingText
    private val valueScroll: ScrollingText
    private val checkView: ImageView
    private val sliderView: ProgressBar
    private var slider: Slider? = null

    private class Slider(val min: Int, val max: Int, val step: Int, val onChange: (Int) -> Unit) {
        var value = min
    }
    private var value: CharSequence? = null
    private var onStep: ((Int) -> Unit)? = null
    private var faded = false

    /** True inside a grey window, where the text is dark; false on the wallpaper. */
    var onWindow: Boolean = false
        set(value) {
            field = value
            applyLook()
        }

    /** What the Info soft key explains about this line. */
    var info: CharSequence? = null
        private set

    val title: CharSequence get() = titleView.text

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isFocusable = true
        isFocusableInTouchMode = false
        isClickable = true
        minimumHeight = dp(MIN_HEIGHT_DP)
        setBackgroundResource(R.drawable.settings_row_background)
        setPadding(dp(8), dp(3), dp(8), dp(3))

        inflate(context, R.layout.view_settings_item, this)
        iconView = findViewById(R.id.settings_item_icon)
        titleView = findViewById(R.id.settings_item_title)
        valueView = findViewById(R.id.settings_item_value)
        titleScroll = ScrollingText(titleView, TextUtils.TruncateAt.END)
        valueScroll = ScrollingText(valueView, TextUtils.TruncateAt.MIDDLE)
        checkView = findViewById(R.id.settings_item_check)
        sliderView = findViewById(R.id.settings_item_slider)
        readAttributes(attrs)
        applyLook()
    }

    private fun readAttributes(attrs: AttributeSet?) {
        val typed = context.obtainStyledAttributes(attrs, R.styleable.SettingsItemView)
        try {
            titleView.text = typed.getString(R.styleable.SettingsItemView_settingTitle)
            info = typed.getString(R.styleable.SettingsItemView_settingInfo)
            val icon = typed.getResourceId(R.styleable.SettingsItemView_settingIcon, 0)
            if (icon != 0) {
                iconView.setImageBitmap(IconBitmaps.pixelArt(resources, icon, dp(ICON_DP)))
                iconView.visibility = View.VISIBLE
                setPadding(dp(3), dp(3), dp(8), dp(3))
            }
        } finally {
            typed.recycle()
        }
    }

    /** A small keycap before the title, naming the key that picks this line. */
    fun setBadge(text: CharSequence) {
        findViewById<TextView>(R.id.settings_item_badge).apply {
            this.text = text
            visibility = View.VISIBLE
        }
    }

    /** Greys the title of a line that holds nothing yet. */
    fun setFaded(faded: Boolean) {
        this.faded = faded
        applyLook()
    }

    fun setTitle(text: CharSequence) {
        titleView.text = text
        titleScroll.update(isFocused)
    }

    fun setValue(text: CharSequence?) {
        value = text
        checkView.visibility = View.GONE
        valueView.visibility = View.VISIBLE
        showValue()
    }

    /** Shows a checkbox in place of a value. */
    fun setChecked(checked: Boolean) {
        // The empty value stays in the row: it is what pushes the checkbox to the right edge.
        value = null
        showValue()
        checkView.visibility = View.VISIBLE
        checkView.setImageResource(if (checked) R.drawable.settings_checkbox_on else R.drawable.settings_checkbox_off)
    }

    /**
     * Makes this a slider line: a bar and its number, which LEFT and RIGHT move by [step] between
     * [min] and [max], also while the key is held. [onChange] gets every new value.
     */
    fun setSlider(min: Int, max: Int, step: Int, onChange: (Int) -> Unit) {
        slider = Slider(min, max, step, onChange)
        sliderView.max = max - min
        sliderView.visibility = View.VISIBLE
    }

    fun setSliderValue(value: Int) {
        val current = slider ?: return
        current.value = value.coerceIn(current.min, current.max)
        sliderView.progress = current.value - current.min
        setValue(current.value.toString())
    }

    private fun nudgeSlider(direction: Int): Boolean {
        val current = slider ?: return false
        val moved = (current.value + direction * current.step).coerceIn(current.min, current.max)
        if (moved != current.value) {
            current.onChange(moved)
        }
        return true
    }

    /** Center and RIGHT call [step] with 1, LEFT with -1. */
    fun setOnStep(step: (Int) -> Unit) {
        onStep = step
        setOnClickListener { step(1) }
        showValue()
    }

    /** Acts on key down so the matching key up, which lands on whatever has focus next, does nothing. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val isCenter = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
        if (isCenter && event.repeatCount == 0) {
            performClick()
            return true
        }
        val sideways = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> -1
            KeyEvent.KEYCODE_DPAD_RIGHT -> 1
            else -> 0
        }
        if (sideways != 0 && nudgeSlider(sideways)) {
            return true
        }
        val step = onStep
        if (step != null && (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            step(if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) 1 else -1)
            return true
        }
        if (wrapAround(keyCode)) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    /** UP on the first line of its list goes to the last one, DOWN on the last to the first. */
    private fun wrapAround(keyCode: Int): Boolean {
        val list = parent as? ViewGroup ?: return false
        val lines = (0 until list.childCount).map(list::getChildAt).filter { it is SettingsItemView && it.visibility == View.VISIBLE }
        val target = WrapAround.listTarget(lines.indexOf(this), lines.size, keyCode) ?: return false
        return lines[target].requestFocus()
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        applyLook()
        titleScroll.update(gainFocus)
        showValue()
    }

    /** The popup over this row closed: Android would scroll again at once. */
    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus && isFocused) {
            titleScroll.update(true)
            valueScroll.update(true)
        }
    }

    private fun showValue() {
        val text = value
        valueView.text = if (onStep != null && isFocused && !text.isNullOrEmpty()) {
            context.getString(R.string.settings_step_value, text)
        } else {
            text
        }
        valueScroll.update(isFocused)
    }

    /** White with a hard black shadow on the wallpaper; plain dark text on the focus bar and in a window. */
    private fun applyLook() {
        val plain = isFocused || onWindow
        val valueColor = if (onWindow && !isFocused) WINDOW_VALUE_COLOR else VALUE_COLOR
        listOf(titleView to (if (faded) VALUE_COLOR else Color.WHITE), valueView to valueColor).forEach { (view, color) ->
            view.setTextColor(if (isFocused || (onWindow && view === titleView)) Color.BLACK else color)
            if (plain) {
                view.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
            } else {
                view.setShadowLayer(1f, dp(1).toFloat(), dp(1).toFloat(), Color.BLACK)
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val MIN_HEIGHT_DP = 32
        private const val ICON_DP = 32
        private const val VALUE_COLOR = 0xFFD8DCF0.toInt()
        private const val WINDOW_VALUE_COLOR = 0xFF505050.toInt()
    }
}
