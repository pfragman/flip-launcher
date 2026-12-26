package com.pfragman.fliplauncher.theme.retro

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import org.xmlpull.v1.XmlPullParser
import kotlin.math.roundToInt

/** Thin horizontal light lines, one every other row: the filler of a 90s window's title bar. Made by retro_stripes.xml. */
class StripesDrawable : Drawable() {
    private var line = 1
    private val paint = Paint().apply { color = LINE_COLOR }

    override fun inflate(resources: Resources, parser: XmlPullParser, attrs: AttributeSet, theme: Resources.Theme?) {
        super.inflate(resources, parser, attrs, theme)
        line = resources.displayMetrics.density.roundToInt().coerceAtLeast(1)
    }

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

    private companion object {
        const val LINE_COLOR = 0xFFA8A8A8.toInt()
    }
}
