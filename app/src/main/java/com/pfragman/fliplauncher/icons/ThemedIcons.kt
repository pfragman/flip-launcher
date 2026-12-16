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
     * these applies, and the caller draws the app's own icon untouched. [ownIcon] is only asked
     * for when the pack has nothing for the app, so a covered app's own icon is never loaded.
     */
    fun render(context: Context, app: LaunchableApp, sizePx: Int, ownIcon: () -> Drawable?): Bitmap? {
        val settings = IconSettings(context)
        val key = app.componentKey
        val pack = settings.packPackage
        val filter = pack?.let { IconPacks.filter(context, it) }
        val framed = pack != null && filter != null && filter.framesPackIcons
        val innerPx = if (filter != null && framed) innerSize(filter, sizePx) else sizePx

        packIcon(context, settings, pack, filter, key, innerPx)?.let { icon ->
            return if (pack != null && filter != null && framed) shape(context, pack, filter, key, icon, sizePx) else icon
        }
        if (pack == null || filter == null || !settings.shapeOtherIcons || !filter.shapesOtherIcons) {
            return null
        }
        val own = ownIcon() ?: return null
        return shape(context, pack, filter, key, IconBitmaps.fromDrawable(own, innerSize(filter, sizePx)), sizePx)
    }

    fun draw(drawable: Drawable, sizePx: Int): Bitmap = IconBitmaps.fromDrawable(drawable, sizePx)

    private fun innerSize(filter: IconPackFilter, sizePx: Int): Int = (sizePx * filter.scale).toInt().coerceAtLeast(1)

    private fun packIcon(
        context: Context, settings: IconSettings, pack: String?, filter: IconPackFilter?, key: String, sizePx: Int
    ): Bitmap? {
        settings.overrideFor(key)?.let { picked ->
            IconPacks.loadIcon(context, picked.packPackage, picked.drawable, sizePx)?.let { return it }
        }
        if (pack == null || filter == null) {
            return null
        }
        for (name in filter.drawablesFor(key) { Calendar.getInstance().get(Calendar.DAY_OF_MONTH) }) {
            IconPacks.loadIcon(context, pack, name, sizePx)?.let { return it }
        }
        return null
    }

    /**
     * The usual icon pack recipe: the icon scaled down in the middle, the mask's opaque parts
     * cut out of it, the pack's background behind and its overlay on top.
     */
    private fun shape(context: Context, pack: String, filter: IconPackFilter, key: String, icon: Bitmap, size: Int): Bitmap {
        val result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(icon, (size - icon.width) / 2f, (size - icon.height) / 2f, paint)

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
        return name?.let { IconPacks.loadIcon(context, pack, it, size) }
    }
}
