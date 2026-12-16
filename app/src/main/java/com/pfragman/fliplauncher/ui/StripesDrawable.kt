package com.pfragman.fliplauncher.ui

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import kotlin.math.roundToInt

/** Thin horizontal light lines, one every other row: the filler of a 90s window's title bar. */
class StripesDrawable(density: Float, color: Int = 0xFFA8A8A8.toInt()) : Drawable() {
    private val line = density.roundToInt().coerceAtLeast(1)
    private val paint = Paint().apply { this.color = color }

    override fun draw(canvas: Canvas) {
        var y = bounds.top
        while (y + line <= bounds.bottom) {
            canvas.drawRect(bounds.left.toFloat(), y.toFloat(), bounds.right.toFloat(), (y + line).toFloat(), paint)
            y += line * 2
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
