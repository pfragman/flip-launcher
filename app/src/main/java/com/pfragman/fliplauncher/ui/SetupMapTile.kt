package com.pfragman.fliplauncher.ui

import android.view.KeyEvent
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.icons.IconBitmaps
import com.pfragman.fliplauncher.theme.slotResource

/** One place on the setup's map of home: the arrow that leads there, a picture and its name. */
class SetupMapTile(private val view: View, val keyCode: Int) {
    private val icon: ImageView = view.findViewById(R.id.setup_tile_icon)

    init {
        view.findViewById<TextView>(R.id.setup_tile_arrow).setText(
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> R.string.arrow_up
                KeyEvent.KEYCODE_DPAD_DOWN -> R.string.arrow_down
                KeyEvent.KEYCODE_DPAD_LEFT -> R.string.arrow_left
                KeyEvent.KEYCODE_DPAD_RIGHT -> R.string.arrow_right
                else -> R.string.arrow_center
            }
        )
    }

    /** [isSmall] leaves room for a longer text below the map. */
    fun show(name: String, @AttrRes iconSlot: Int?, isSeen: Boolean, isSmall: Boolean) {
        view.findViewById<TextView>(R.id.setup_tile_name).text = name
        view.findViewById<View>(R.id.setup_tile_check).isVisible = isSeen
        view.isActivated = isSeen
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
        const val ICON_DP = 32
        const val SMALL_ICON_DP = 18
    }
}
