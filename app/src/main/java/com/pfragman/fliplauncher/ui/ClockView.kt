package com.pfragman.fliplauncher.ui

import android.content.Context
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.format.DateFormat
import android.text.style.RelativeSizeSpan
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.clock.ClockFormatter
import com.pfragman.fliplauncher.clock.ClockSettings
import com.pfragman.fliplauncher.clock.ClockTypefaces
import java.util.Locale

/** Time and date stacked and centered; [apply] styles it, [refresh] redraws the current moment. */
class ClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val timeView: TextView
    private val dateView: TextView
    private var timePattern = "HH:mm"
    private var datePattern = "EEE d MMM"

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        isFocusable = false
        inflate(context, R.layout.view_clock, this)
        timeView = findViewById(R.id.clock_time)
        dateView = findViewById(R.id.clock_date)
        apply(ClockSettings())
    }

    fun apply(settings: ClockSettings) {
        visibility = if (settings.enabled) View.VISIBLE else View.GONE
        val locale = Locale.getDefault()
        timePattern = ClockFormatter.timePattern(settings.timeFormat, DateFormat.is24HourFormat(context))
        datePattern = DateFormat.getBestDateTimePattern(locale, "EEEdMMM")

        val typeface = ClockTypefaces.resolve(context, settings)
        timeView.typeface = typeface
        dateView.typeface = typeface
        timeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.timeSp.toFloat())
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.dateSp)
        dateView.visibility = if (settings.showDate) View.VISIBLE else View.GONE
        refresh()
    }

    fun refresh(nowMs: Long = System.currentTimeMillis()) {
        val locale = Locale.getDefault()
        timeView.text = buildTimeText(nowMs, locale)
        dateView.text = ClockFormatter.formatDate(nowMs, datePattern, locale)
    }

    /** 12-hour times get a small AM/PM marker so the digits stay on one line at every size. */
    private fun buildTimeText(nowMs: Long, locale: Locale): CharSequence {
        if (!timePattern.contains('a')) {
            return ClockFormatter.formatTime(nowMs, timePattern, locale)
        }
        val digits = ClockFormatter.formatTime(nowMs, "h:mm", locale)
        val marker = ClockFormatter.formatTime(nowMs, "a", locale)
        return SpannableStringBuilder(digits).apply {
            append(" ")
            val start = length
            append(marker)
            setSpan(RelativeSizeSpan(0.4f), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
