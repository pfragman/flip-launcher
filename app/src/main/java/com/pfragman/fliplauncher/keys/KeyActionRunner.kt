package com.pfragman.fliplauncher.keys

import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import android.provider.MediaStore
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.calls.PhoneCall
import com.pfragman.fliplauncher.data.AppLauncher
import com.pfragman.fliplauncher.data.LaunchableApp
import com.pfragman.fliplauncher.navigation.LauncherPageId
import com.pfragman.fliplauncher.ui.ShortMessage

/** Carries out what a key is set to. */
class KeyActionRunner(private val activity: Activity, private val openPage: (LauncherPageId) -> Unit) {

    /** False when the phone has nothing to open for it. */
    fun run(action: KeyAction): Boolean = when (action) {
        KeyAction.Nothing -> true
        is KeyAction.App -> launch(action)
        is KeyAction.Page -> {
            openPage(action.page)
            true
        }
        is KeyAction.Call -> start(PhoneCall.intent(action.number, direct = PhoneCall.isAllowed(activity)))
        is KeyAction.Dial -> start(PhoneCall.intent(action.text, direct = false))
        KeyAction.Contacts -> start(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI))
        KeyAction.Camera -> start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
    }

    private fun launch(action: KeyAction.App): Boolean {
        val (packageName, className) = action.componentKey.split("/", limit = 2)
        if (!AppLauncher.launch(activity, LaunchableApp("", packageName, className))) {
            ShortMessage.show(activity, R.string.error_app_launch_failed)
        }
        return true
    }

    private fun start(intent: Intent): Boolean {
        return runCatching { activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }
}
