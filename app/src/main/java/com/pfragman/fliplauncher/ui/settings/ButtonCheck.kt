package com.pfragman.fliplauncher.ui.settings

import android.app.Dialog
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.keys.KeyCatalog
import com.pfragman.fliplauncher.keys.KeyMappingStore
import com.pfragman.fliplauncher.keys.PhoneKeys
import com.pfragman.fliplauncher.ui.SettingInfoDialog
import com.pfragman.fliplauncher.ui.SoftKey
import com.pfragman.fliplauncher.ui.SoftKeyRoles
import com.pfragman.fliplauncher.ui.StripesDrawable

/**
 * Walks through the phone's buttons: which one selects, which ones belong to the words at the bottom
 * of the screen, then every other button once, to name it and to notice the ones the phone keeps.
 */
class ButtonCheck(
    private val activity: MainActivity,
    private val settings: SettingsRepository,
    private val store: KeyMappingStore,
    private val onClosed: () -> Unit
) {
    private val labels = KeyLabels(activity, store, settings::getSoftKeyMap)
    private val present = PhoneKeys.present()
    private var prompt: Dialog? = null

    fun start() {
        if (store.isCheckDone()) {
            store.restartCheck()
        }
        askSelect(null)
    }

    private fun askSelect(note: String?): Unit = ask(1, text(R.string.check_select), note, retry = { askSelect(null) }) { code ->
        val map = SoftKeyRoles.withCenter(settings.getSoftKeyMap(), code)
        if (map == null) {
            askSelect(text(R.string.check_refused))
        } else {
            settings.setSoftKeyMap(map)
            askSoftKey(SoftKey.LEFT, null)
        }
    }

    private fun askSoftKey(key: SoftKey, note: String?): Unit {
        val isLeft = key == SoftKey.LEFT
        val question = text(if (isLeft) R.string.check_left else R.string.check_right)
        ask(if (isLeft) 2 else 3, question, note, retry = { askSoftKey(key, null) }) { code ->
            val next: () -> Unit = { if (isLeft) askSoftKey(SoftKey.RIGHT, null) else askOthers(null) }
            val map = SoftKeyRoles.withSoftKey(settings.getSoftKeyMap(), key, code)
            when {
                isSelect(code) -> next()
                map == null -> askSoftKey(key, text(R.string.check_refused))
                else -> {
                    settings.setSoftKeyMap(map)
                    next()
                }
            }
        }
    }

    private fun askOthers(note: String?) {
        val left = KeyCatalog.listed(present, store.pressedKeys()).filter { labels.canRename(it) && !store.isSeen(it) }
        if (left.isEmpty()) {
            finish()
            return
        }
        val question = activity.getString(R.string.check_others, left.joinToString { labels.name(it) })
        ask(4, question, note, retry = { askOthers(null) }, onNeverArrived = { nameKey(it) }) { code ->
            when {
                isSelect(code) -> finish()
                KeyCatalog.isFixed(code) -> askOthers(text(R.string.check_fixed))
                !labels.canRename(code) -> askOthers(activity.getString(R.string.check_works, labels.name(code)))
                else -> {
                    store.setPhoneKey(code, false)
                    nameKey(code)
                }
            }
        }
    }

    private fun nameKey(keyCode: Int) {
        store.setSeen(keyCode)
        KeyNameDialog.show(activity, store, labels, keyCode) { askOthers(null) }
    }

    /** Stopped with Back: the next check asks for every button again. */
    private fun stop() {
        store.restartCheck()
        onClosed()
    }

    private fun finish() {
        store.setCheckDone()
        SettingInfoDialog.show(activity, text(R.string.check_title), text(R.string.check_done), onClosed)
    }

    /**
     * Shows [question] and waits for a key. When the phone answers that key itself, it is noted as
     * the phone's and the same question comes again, since such a key can't do a job in the launcher.
     */
    private fun ask(
        step: Int,
        question: String,
        note: String?,
        retry: () -> Unit,
        onNeverArrived: ((Int) -> Unit)? = null,
        onKey: (Int) -> Unit
    ) {
        closePrompt()
        prompt = showPrompt(activity.getString(R.string.check_step, step, STEPS), listOfNotNull(note, question).joinToString("\n\n"))
        val reacted = { keyCode: Int? ->
            closePrompt()
            // End and the like also cover the launcher, but that is their job and nothing to remember.
            val known = (keyCode ?: store.keyKeptByAndroid(present))?.takeIf { !KeyCatalog.isFixed(it) && labels.canRename(it) }
            if (known != null) {
                store.setPhoneKey(known, true)
                settings.setSoftKeyMap(SoftKeyRoles.without(settings.getSoftKeyMap(), known))
            }
            when {
                // Its name window came up with the press and is still open.
                known != null && keyCode != null && onNeverArrived != null -> Unit
                known != null && onNeverArrived != null -> onNeverArrived(known)
                else -> SettingInfoDialog.show(activity, text(R.string.key_phone_title), text(R.string.check_phone_key), onClosed = retry)
            }
        }
        activity.captureNextKey(onPhoneReacted = reacted) { code ->
            closePrompt()
            if (code == null) stop() else onKey(code)
        }
    }

    private fun isSelect(keyCode: Int): Boolean {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == settings.getSoftKeyMap().center
    }

    private fun closePrompt() {
        prompt?.dismiss()
        prompt = null
    }

    private fun showPrompt(title: String, message: String): Dialog = ButtonPrompt.show(activity, title, message)

    private fun text(res: Int): String = activity.getString(res)

    private companion object {
        const val STEPS = 4
    }
}

/** A window that only says what to press. It takes no keys, so the launcher itself gets the button. */
object ButtonPrompt {
    private const val WIDTH_FRACTION = 0.88f

    fun show(activity: MainActivity, title: String, message: String): Dialog {
        val dialog = Dialog(activity, R.style.Theme_Fliplauncher_RetroPopup)
        dialog.setContentView(R.layout.dialog_setting_info)
        dialog.findViewById<TextView>(R.id.retro_title).text = title
        dialog.findViewById<View>(R.id.retro_title_stripes).background = StripesDrawable(activity.resources.displayMetrics.density)
        dialog.findViewById<TextView>(R.id.setting_info_text).apply {
            text = message
            isFocusable = false
        }
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        dialog.show()
        dialog.window?.setLayout((activity.resources.displayMetrics.widthPixels * WIDTH_FRACTION).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
        return dialog
    }
}
