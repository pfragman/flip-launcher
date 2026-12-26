package com.pfragman.fliplauncher.theme

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.annotation.StyleRes
import androidx.appcompat.content.res.AppCompatResources
import com.pfragman.fliplauncher.R

/**
 * The looks the launcher can have. Each one is a style that fills the slots of theme_slots.xml and
 * keeps its drawables and colors in src/main/themes/<name>/res. To add one: make that folder, add
 * it to the res directories in build.gradle.kts, and add an entry here. Icon packs are separate.
 */
enum class LauncherTheme(@param:StyleRes val slots: Int) {
    RETRO(R.style.ThemeSlots_Retro);

    companion object {
        /** The theme in use. The only one so far; a second one makes this a setting. */
        val current: LauncherTheme get() = RETRO

        /** Must run before the activity's first layout is read. Its popups take the slots over from it. */
        fun applyTo(activity: Activity) = activity.theme.applyStyle(current.slots, true)
    }
}

/** What the theme put in a slot: the id of its drawable, picture or color. */
fun Context.slotResource(@AttrRes slot: Int): Int {
    val value = TypedValue()
    check(theme.resolveAttribute(slot, value, true) && value.resourceId != 0) {
        "The theme leaves ${resources.getResourceEntryName(slot)} empty"
    }
    return value.resourceId
}

fun Context.slotColor(@AttrRes slot: Int): Int = getColor(slotResource(slot))

fun Context.slotColors(@AttrRes slot: Int): ColorStateList = AppCompatResources.getColorStateList(this, slotResource(slot))

fun Context.slotDrawable(@AttrRes slot: Int): Drawable? = AppCompatResources.getDrawable(this, slotResource(slot))
