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

    /** The middle square of a photo, made smaller without jagged edges: halved until close, then fitted. */
    fun shrunk(source: Bitmap, sizePx: Int): Bitmap {
        val side = minOf(source.width, source.height)
        var result = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
        while (result.width >= sizePx * 2) {
            result = Bitmap.createScaledBitmap(result, result.width / 2, result.height / 2, true)
        }
        return Bitmap.createScaledBitmap(result, sizePx, sizePx, true)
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
