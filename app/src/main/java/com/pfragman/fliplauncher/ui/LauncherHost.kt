package com.pfragman.fliplauncher.ui

import android.app.Dialog
import android.content.Context
import android.content.ContextWrapper
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import com.pfragman.fliplauncher.keys.KeySlot
import com.pfragman.fliplauncher.navigation.LauncherPageId
import com.pfragman.fliplauncher.setup.SetupStage

/** What the pages and popups may ask of the activity that shows them. */
interface LauncherHost {
    /** The app list's row and letter views, kept between visits so opening it does not inflate them again. */
    val appListRows: RecyclerView.RecycledViewPool

    fun navigateTo(page: LauncherPageId)

    /** The labels on the modifier key bar may have changed. */
    fun refreshModifierKeys()

    /** A popup shows its own labels (e.g. Close) while it is open, and all but it and the bar goes dark. */
    fun setModifierKeyOverride(popup: Dialog, keys: ModifierKeys?)

    /** Settings changed the picture or how it is shown; the page is see-through, so show it at once. */
    fun refreshWallpaper()

    // ---- Choosing an app in the app list for something else

    /** Set while the app list is open to choose an app for this favorites slot. */
    val favoritePickSlot: Int?

    /** Set while the app list is open to choose the app this key opens. */
    val keyPickSlot: KeySlot?

    /** Opens the app list so the app chosen next goes into favorites slot [slot]. */
    fun pickAppForFavoriteSlot(slot: Int, fromEditMode: Boolean = false)

    /** Leaves picking, chosen or cancelled, and returns to favorites with that slot focused. */
    fun endFavoritePick()

    fun takeFavoriteFocusSlot(): Int?

    /** True once after a pick that was started from the favorites edit mode. */
    fun takeFavoriteReturnToEdit(): Boolean

    /** Opens the app list so the app chosen next is what [slot] opens. */
    fun pickAppForKey(slot: KeySlot)

    /** Leaves picking, with the chosen app or null when cancelled, and returns to that key's window in Settings. */
    fun endKeyPick(componentKey: String?)

    /** Where Settings should go on after the app list, once. */
    fun takeEndedKeyPick(): EndedKeyPick?

    class EndedKeyPick(val slot: KeySlot, val picked: Boolean)

    // ---- Learning keys

    /**
     * Asks for the next key the user presses; Back cancels and gives null. [onPhoneReacted]
     * is told when the phone opened something for that key itself, with null when the key never got here.
     */
    fun captureNextKey(onPhoneReacted: ((Int?) -> Unit)? = null, onCaptured: (Int?) -> Unit)

    /** Also called before Settings opens another app itself, so that is not taken for the phone's doing. */
    fun cancelKeyCapture()

    /** The key asked for last is still watched, see [com.pfragman.fliplauncher.keys.KeyLearner.stopWaiting]. */
    fun stopWaitingForKey()

    // ---- First-start setup

    /** Setup went on to this screen; it opens there again after a restart. */
    fun setSetupStage(stage: SetupStage)

    /** Shows the whole setup again, from Settings. */
    fun startSetup()

    fun finishSetup()
}

val Fragment.launcher: LauncherHost? get() = activity as? LauncherHost

/** Views and dialogs wrap the activity in a context or more of their own, so look through them. */
val Context.launcher: LauncherHost?
    get() {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is LauncherHost) {
                return current
            }
            current = current.baseContext
        }
        return null
    }
