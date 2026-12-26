package com.pfragman.fliplauncher.keys

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.MediaStore
import android.widget.Toast
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.AppLauncher
import com.pfragman.fliplauncher.data.LaunchableApp

/** Carries out what a key is set to. */
class KeyActionRunner(private val activity: MainActivity) {

    /** False when the phone has nothing to open for it. */
    fun run(action: KeyAction): Boolean = when (action) {
        KeyAction.Nothing -> true
        is KeyAction.App -> launch(action)
        is KeyAction.Page -> {
            activity.navigateTo(action.page)
            true
        }
        is KeyAction.Call -> call(action.number)
        is KeyAction.Dial -> start(Intent(Intent.ACTION_DIAL, tel(action.text)))
        KeyAction.Contacts -> start(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI))
        KeyAction.Camera -> start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
    }

    private fun launch(action: KeyAction.App): Boolean {
        val (packageName, className) = action.componentKey.split("/", limit = 2)
        if (!AppLauncher.launch(activity, LaunchableApp("", packageName, className))) {
            Toast.makeText(activity, R.string.error_app_launch_failed, Toast.LENGTH_SHORT).show()
        }
        return true
    }

    /** Without the permission the dialer opens with the number filled in, one press away from calling. */
    private fun call(number: String): Boolean {
        val granted = activity.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        return start(Intent(if (granted) Intent.ACTION_CALL else Intent.ACTION_DIAL, tel(number)))
    }

    private fun tel(number: String): Uri = Uri.fromParts("tel", number, null)

    private fun start(intent: Intent): Boolean {
        return runCatching { activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }
}
