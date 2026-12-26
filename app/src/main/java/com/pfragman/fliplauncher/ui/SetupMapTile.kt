package com.pfragman.fliplauncher.ui

import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.icons.IconBitmaps
import com.pfragman.fliplauncher.theme.slotResource

/** One place on the setup's map of home: on the key that leads there, a picture and its name. */
class SetupMapTile(private val view: View, val keyCode: Int) {
    private val icon: ImageView = view.findViewById(R.id.setup_tile_icon)

    /** [isSmall] leaves room for a longer text below the map. */
    fun show(name: String, @AttrRes iconSlot: Int?, isSeen: Boolean, isSmall: Boolean) {
        view.findViewById<TextView>(R.id.setup_tile_name).text = name
        view.findViewById<View>(R.id.setup_tile_check).isVisible = isSeen
        icon.isVisible = iconSlot != null
        if (iconSlot != null) {
            val size = ((if (isSmall) SMALL_ICON_DP else ICON_DP) * view.resources.displayMetrics.density).toInt()
            icon.updateLayoutParams {
                width = size
                height = size
            }
            icon.setImageBitmap(IconBitmaps.pixelArt(view.resources, view.context.slotResource(iconSlot), size))
        }
    }

    private companion object {
        const val ICON_DP = 24
        const val SMALL_ICON_DP = 18
    }
}
