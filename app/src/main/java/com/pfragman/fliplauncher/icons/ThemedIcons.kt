package com.pfragman.fliplauncher.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.Drawable
import com.pfragman.fliplauncher.data.IconSettings
import com.pfragman.fliplauncher.data.LaunchableApp
import java.util.Calendar

/** Draws an app's icon the way the icon settings ask for it. */
object ThemedIcons {

    /**
     * The icon at [sizePx], in this order: the icon the user picked for this app, the pack's icon
     * for it, the app's own icon dressed in the pack's background and mask. Null when none of
     * these applies, and the caller draws the app's own icon untouched.
     */
    fun render(context: Context, app: LaunchableApp, sizePx: Int, ownIcon: () -> Drawable?): Bitmap? {
        val settings = IconSettings(context)
        val key = app.componentKey
        settings.overrideFor(key)?.let { picked ->
            IconPacks.loadDrawable(context, picked.packPackage, picked.drawable, sizePx)?.let { return draw(it, sizePx) }
        }
        val pack = settings.packPackage ?: return null
        val filter = IconPacks.filter(context, pack) ?: return null
        for (name in filter.drawablesFor(key) { Calendar.getInstance().get(Calendar.DAY_OF_MONTH) }) {
            IconPacks.loadDrawable(context, pack, name, sizePx)?.let { return draw(it, sizePx) }
        }
        if (!settings.shapeOtherIcons || !filter.shapesOtherIcons) {
            return null
        }
        return shape(context, pack, filter, key, ownIcon() ?: return null, sizePx)
    }

    fun draw(drawable: Drawable, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    /**
     * The usual icon pack recipe: the app's icon scaled down in the middle, the mask's opaque
     * parts cut out of it, the pack's background behind and its overlay on top.
     */
    private fun shape(context: Context, pack: String, filter: IconPackFilter, key: String, icon: Drawable, size: Int): Bitmap {
        val result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val inner = (size * filter.scale).toInt().coerceAtLeast(1)
        val offset = (size - inner) / 2
        icon.setBounds(offset, offset, offset + inner, offset + inner)
        icon.draw(canvas)

        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        layer(context, pack, filter.mask, size)?.let {
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            canvas.drawBitmap(it, 0f, 0f, paint)
        }
        layer(context, pack, filter.backFor(key), size)?.let {
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OVER)
            canvas.drawBitmap(it, 0f, 0f, paint)
        }
        layer(context, pack, filter.upon, size)?.let {
            paint.xfermode = null
            canvas.drawBitmap(it, 0f, 0f, paint)
        }
        return result
    }

    private fun layer(context: Context, pack: String, name: String?, size: Int): Bitmap? {
        val drawable = name?.let { IconPacks.loadDrawable(context, pack, it, size) } ?: return null
        return draw(drawable, size)
    }
}
