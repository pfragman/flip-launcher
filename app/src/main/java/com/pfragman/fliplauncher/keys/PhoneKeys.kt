package com.pfragman.fliplauncher.keys

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.view.InputDevice
import android.view.KeyEvent

/** What the phone itself says about its keys. */
object PhoneKeys {

    /** Every key code the built-in keypads and buttons can send, asked from Android's input devices. */
    fun present(): Set<Int> {
        val codes = IntArray(KeyEvent.getMaxKeyCode()) { it + 1 }
        return InputDevice.getDeviceIds().toList()
            .mapNotNull(InputDevice::getDevice)
            .filter { !it.isVirtual && !isExternal(it) && it.sources and InputDevice.SOURCE_KEYBOARD == InputDevice.SOURCE_KEYBOARD }
            .flatMap { device -> device.hasKeys(*codes).let { has -> codes.filterIndexed { index, _ -> has[index] } } }
            .toSet()
    }

    private fun isExternal(device: InputDevice): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && device.isExternal

    /**
     * The phone's own screen for its programmable keys. Android has no standard one, so this looks
     * through the phone's built-in apps for a screen named after setting keys; null when there is none.
     */
    fun settingsScreen(context: Context): ComponentName? {
        val screens = context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN), 0).map { it.activityInfo }
        return screens
            .filter { it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 && canOpen(context, it) }
            .filter { KeyScreenNames.looksLikeKeySettings(it.name) }
            .minByOrNull { it.name.length }
            ?.let { ComponentName(it.packageName, it.name) }
    }

    private fun canOpen(context: Context, screen: ActivityInfo): Boolean {
        return screen.exported && screen.enabled &&
            (screen.permission == null || context.checkSelfPermission(screen.permission) == PackageManager.PERMISSION_GRANTED)
    }
}

/** Recognises a screen like "CustomizeKeyActivity" or "ProgrammableKeySettings" by its class name. */
object KeyScreenNames {
    private val SETS_KEYS = Regex(
        "(?i:customi[sz]e|custom|program(m?able)?|shortcut|assign|hard(ware)?|multi|side|convenience|smart|quick|function)_?(?i:keys?|buttons?)(?![a-z])"
    )
    private val PART_OF_IT = Regex("picker|chooser|dialog|receiver", RegexOption.IGNORE_CASE)

    fun looksLikeKeySettings(className: String): Boolean {
        val name = className.substringAfterLast('.')
        return SETS_KEYS.containsMatchIn(name) && !PART_OF_IT.containsMatchIn(name)
    }
}
