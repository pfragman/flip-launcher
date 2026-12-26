package com.pfragman.fliplauncher.ui

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout
import android.widget.TextView
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.theme.slotDrawable

/** The bar at the bottom: left soft key, center square, right soft key. A soft key without a job shows no button. */
class SoftKeyBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val leftLabel: TextView
    private val rightLabel: TextView

    init {
        orientation = HORIZONTAL
        background = context.slotDrawable(R.attr.themeSoftKeyBar)
        val density = resources.displayMetrics.density
        setPadding((4 * density).toInt(), (6 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
        inflate(context, R.layout.view_soft_key_bar, this)
        leftLabel = findViewById(R.id.soft_key_left)
        rightLabel = findViewById(R.id.soft_key_right)
    }

    fun show(keys: SoftKeys) {
        listOf(leftLabel to keys.left, rightLabel to keys.right).forEach { (key, label) ->
            key.text = label.orEmpty()
            key.visibility = if (label.isNullOrEmpty()) INVISIBLE else VISIBLE
        }
    }

    fun leftText(): CharSequence = leftLabel.text

    fun rightText(): CharSequence = rightLabel.text
}
