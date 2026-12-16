package com.pfragman.fliplauncher.icons

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.Drawable

/** Turns icon sources into square bitmaps of the size they are shown at. */
object IconBitmaps {

    fun fromDrawable(drawable: Drawable, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    /**
     * A small pixel-art picture enlarged without blurring it: first by a whole factor with hard
     * pixel edges, then smoothed down the last bit to the exact size.
     */
    fun pixelArt(resources: Resources, id: Int, sizePx: Int): Bitmap? {
        val options = BitmapFactory.Options().apply { inScaled = false }
        val raw = BitmapFactory.decodeResource(resources, id, options) ?: return null
        val factor = ((sizePx + raw.width - 1) / raw.width).coerceAtLeast(1)
        val enlarged = if (factor == 1) raw else Bitmap.createScaledBitmap(raw, raw.width * factor, raw.height * factor, false)
        return if (enlarged.width == sizePx) enlarged else Bitmap.createScaledBitmap(enlarged, sizePx, sizePx, true)
    }
}
