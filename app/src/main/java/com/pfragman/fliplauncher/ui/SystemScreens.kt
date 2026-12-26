package com.pfragman.fliplauncher.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings

/**
 * Screens of other apps that the quick settings tiles hand work to. Where Android has no public
 * intent (hotspot, tethering), the phone's own screens are named: the keypad-friendly Kyocera
 * page first, then the AOSP one, then a general settings page.
 */
object SystemScreens {
    private const val KYOCERA_SETTINGS = "jp.kyocera.settings.nfp"
    private const val AOSP_SETTINGS = "com.android.settings"
    private const val SECONDS_PER_MINUTE = 60

    /** Opens with the Wi-Fi switch on top and the networks below it. */
    fun openWifi(context: Context): Boolean = open(context, Intent(Settings.ACTION_WIFI_SETTINGS))

    /** Airplane mode, mobile network and data usage. */
    fun openWirelessSettings(context: Context): Boolean = open(context, Intent(Settings.ACTION_WIRELESS_SETTINGS))

    /** The Wi-Fi hotspot page, whose top row switches the hotspot on or off. */
    fun openHotspot(context: Context): Boolean =
        open(context, Intent("$KYOCERA_SETTINGS.WIFI_TETHER_SETTINGS"), Intent("$AOSP_SETTINGS.WIFI_TETHER_SETTINGS")) ||
            openTethering(context)

    /** Wi-Fi hotspot, USB tethering and Bluetooth tethering. */
    private fun openTethering(context: Context): Boolean = open(
        context,
        Intent().setComponent(ComponentName(KYOCERA_SETTINGS, "$KYOCERA_SETTINGS.core.Settings\$TetherSettingsActivity")),
        Intent().setComponent(ComponentName(AOSP_SETTINGS, "$AOSP_SETTINGS.Settings\$TetherSettingsActivity")),
        Intent(Settings.ACTION_WIRELESS_SETTINGS)
    )

    /** The Bluetooth menu; its paired-device list is not reachable from outside the settings app. */
    fun openBluetooth(context: Context): Boolean = open(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

    fun openSound(context: Context): Boolean = open(context, Intent(Settings.ACTION_SOUND_SETTINGS))

    fun openDoNotDisturb(context: Context): Boolean =
        open(context, Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS), Intent(Settings.ACTION_SOUND_SETTINGS))

    fun openDoNotDisturbAccess(context: Context): Boolean =
        open(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))

    /** Where the user allows "Modify system settings", which switching the hotspot needs. */
    fun openWriteSettingsAccess(context: Context): Boolean =
        open(context, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.fromParts("package", context.packageName, null)))

    /** The clock app runs and rings the timer, so the launcher keeps nothing running for it. */
    fun startTimer(context: Context, minutes: Int): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, minutes * SECONDS_PER_MINUTE)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        return open(context, intent)
    }

    /** The clock app's running timers, to see or cancel one. */
    /**
     * The Kyocera Clock takes SHOW_TIMERS but opens nothing, so its own Countdown Timer entry (a
     * launcher activity, like an app icon) comes first.
     */
    fun showTimers(context: Context): Boolean = open(
        context,
        Intent(Intent.ACTION_MAIN).setComponent(ComponentName("com.android.deskclock", "com.android.deskclock.TimerListActivity")),
        Intent(AlarmClock.ACTION_SHOW_TIMERS)
    )

    /** Starts the first of [intents] the phone can open; false when none of them exists. */
    fun open(context: Context, vararg intents: Intent): Boolean {
        return intents.any { intent ->
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }
    }
}
