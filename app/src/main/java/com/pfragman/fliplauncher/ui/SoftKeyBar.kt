package com.pfragman.fliplauncher.ui

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout
import android.widget.TextView
import com.pfragman.fliplauncher.R

/** The gray three-part bar of the phone's own apps: left soft key, center square, right soft key. */
class SoftKeyBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val leftLabel: TextView
    private val rightLabel: TextView

    init {
        orientation = HORIZONTAL
        setBackgroundColor(context.getColor(R.color.soft_key_bar))
        inflate(context, R.layout.view_soft_key_bar, this)
        leftLabel = findViewById(R.id.soft_key_left)
        rightLabel = findViewById(R.id.soft_key_right)
    }

    fun show(keys: SoftKeys) {
        leftLabel.text = keys.left.orEmpty()
        rightLabel.text = keys.right.orEmpty()
    }

    fun leftText(): CharSequence = leftLabel.text

    fun rightText(): CharSequence = rightLabel.text
}
