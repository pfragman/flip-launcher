package com.pfragman.fliplauncher.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.telecom.TelecomManager
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.calls.SpeedDial
import com.pfragman.fliplauncher.calls.SpeedDialEntry
import com.pfragman.fliplauncher.data.SpeedDialStore
import com.pfragman.fliplauncher.icons.IconBitmaps
import com.pfragman.fliplauncher.navigation.LauncherPageId

/**
 * The list the pick-up key opens: nine people to call with one press. Center or the pick-up key
 * calls the focused one, keys 1 to 9 call theirs directly, and an empty line picks a contact.
 */
class SpeedDialFragment : Fragment(R.layout.fragment_speed_dial), SoftKeyPage, PageNavigationHandler {

    private lateinit var store: SpeedDialStore
    private var rows: List<SettingsItemView> = emptyList()
    private var slots: List<SpeedDialEntry?> = emptyList()
    private var focusSlot = 0
    private var pickSlot = NO_SLOT
    private var pendingCall: String? = null

    private val pickContact = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val slot = pickSlot
        pickSlot = NO_SLOT
        val picked = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && picked != null && slot != NO_SLOT) {
            storePicked(slot, picked)
        }
    }

    private val askToCall = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pendingCall?.let { place(it, direct = granted) }
        pendingCall = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = SpeedDialStore(requireContext())
        pickSlot = savedInstanceState?.getInt(STATE_PICK_SLOT, NO_SLOT) ?: NO_SLOT
        focusSlot = savedInstanceState?.getInt(STATE_FOCUS_SLOT, 0) ?: 0
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val density = resources.displayMetrics.density
        view.findViewById<View>(R.id.speed_dial_title_stripes).background = StripesDrawable(density)
        val iconSize = resources.getDimensionPixelSize(R.dimen.settings_title_icon_size)
        view.findViewById<ImageView>(R.id.speed_dial_title_icon)
            .setImageBitmap(IconBitmaps.pixelArt(resources, R.drawable.retro_phone, iconSize))

        val list = view.findViewById<LinearLayout>(R.id.speed_dial_rows)
        rows = List(SpeedDial.SLOTS) { slot ->
            SettingsItemView(requireContext()).also { row ->
                row.setBadge((slot + 1).toString())
                row.setOnClickListener { onSlotChosen(slot) }
                row.setOnFocusChangeListener { _, focused ->
                    if (focused) {
                        focusSlot = slot
                        (activity as? MainActivity)?.refreshSoftKeys()
                    }
                }
                list.addView(row, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        render()
        rows.getOrNull(focusSlot)?.requestFocus()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_PICK_SLOT, pickSlot)
        outState.putInt(STATE_FOCUS_SLOT, focusSlot)
    }

    override fun onDestroyView() {
        rows = emptyList()
        super.onDestroyView()
    }

    private fun render() {
        slots = store.load()
        rows.forEachIndexed { slot, row ->
            val entry = slots[slot]
            row.setTitle(entry?.name ?: getString(R.string.speed_dial_empty))
            row.setValue(entry?.label)
            row.setFaded(entry == null)
        }
        (activity as? MainActivity)?.refreshSoftKeys()
    }

    private fun onSlotChosen(slot: Int) {
        val entry = slots.getOrNull(slot)
        if (entry == null) pick(slot) else call(entry.number)
    }

    override fun handleBack(): Boolean = false

    /** The pick-up key acts like Center; a number key calls its slot, or moves to it while it is empty. */
    override fun handleKey(keyCode: Int): Boolean {
        if (keyCode == KeyEvent.KEYCODE_CALL) {
            onSlotChosen(focusSlot)
            return true
        }
        val slot = SpeedDial.slotForKey(keyCode) ?: return false
        val entry = slots.getOrNull(slot)
        if (entry == null) rows.getOrNull(slot)?.requestFocus() else call(entry.number)
        return true
    }

    override fun softKeys(): SoftKeys = SoftKeys(
        left = getString(R.string.soft_key_log),
        right = if (slots.getOrNull(focusSlot) != null) getString(R.string.soft_key_edit) else null
    )

    override fun onSoftKey(key: SoftKey): Boolean {
        when (key) {
            SoftKey.LEFT -> openCallLog()
            SoftKey.RIGHT -> if (slots.getOrNull(focusSlot) != null) showEditMenu(focusSlot) else return false
        }
        return true
    }

    private fun pick(slot: Int) {
        pickSlot = slot
        val intent = Intent(Intent.ACTION_PICK).setType(Phone.CONTENT_TYPE)
        runCatching { pickContact.launch(intent) }.onFailure {
            pickSlot = NO_SLOT
            toast(R.string.speed_dial_open_failed)
        }
    }

    /** The picker lends this one row of the phone book; its name and number are copied out here. */
    private fun storePicked(slot: Int, picked: Uri) {
        val entry = runCatching {
            requireContext().contentResolver
                .query(picked, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.TYPE, Phone.LABEL), null, null, null)
                ?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    val number = cursor.getString(1)?.trim().orEmpty()
                    if (number.isEmpty()) return@use null
                    val label = Phone.getTypeLabel(resources, cursor.getInt(2), cursor.getString(3))?.toString()
                    SpeedDialEntry(cursor.getString(0)?.takeIf { it.isNotBlank() } ?: number, number, label)
                }
        }.getOrNull()
        if (entry == null) {
            toast(R.string.speed_dial_pick_failed)
            return
        }
        focusSlot = slot
        store.save(store.load().toMutableList().also { it[slot] = entry })
        if (isResumed) {
            render()
        }
    }

    private fun showEditMenu(slot: Int) {
        val entry = slots.getOrNull(slot) ?: return
        val menu = RetroListDialog(requireContext())
        menu.setTitle(entry.name)
        fun row(titleRes: Int, action: () -> Unit) = menu.addRow(getString(titleRes)) {
            menu.dialog.dismiss()
            action()
        }
        row(R.string.speed_dial_replace) { pick(slot) }
        if (SpeedDial.moveTarget(slot, -1) != null) row(R.string.speed_dial_move_up) { move(slot, -1) }
        if (SpeedDial.moveTarget(slot, 1) != null) row(R.string.speed_dial_move_down) { move(slot, 1) }
        row(R.string.soft_key_remove) {
            store.save(slots.toMutableList().also { it[slot] = null })
            render()
        }
        menu.show()
    }

    private fun move(slot: Int, direction: Int) {
        val target = SpeedDial.moveTarget(slot, direction) ?: return
        store.save(SpeedDial.moved(slots, slot, direction))
        focusSlot = target
        render()
        rows.getOrNull(target)?.requestFocus()
    }

    private fun call(number: String) {
        val granted = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            place(number, direct = true)
        } else {
            pendingCall = number
            askToCall.launch(Manifest.permission.CALL_PHONE)
        }
    }

    /** Without the permission the dialer opens with the number filled in, one press away from calling. */
    private fun place(number: String, direct: Boolean) {
        val action = if (direct) Intent.ACTION_CALL else Intent.ACTION_DIAL
        runCatching { startActivity(Intent(action, Uri.fromParts("tel", number, null))) }
            .onSuccess { (activity as? MainActivity)?.navigateTo(LauncherPageId.MAIN) }
            .onFailure { toast(R.string.speed_dial_open_failed) }
    }

    /** The dialer's own call log, by name when it can be found so no chooser comes up. */
    private fun openCallLog() {
        val context = requireContext()
        val intent = Intent(Intent.ACTION_VIEW).setType(CallLog.Calls.CONTENT_TYPE)
        val dialer = context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
        val screens = context.packageManager.queryIntentActivities(intent, 0).map { it.activityInfo }
            .filter { it.packageName == dialer }
        val screen = screens.firstOrNull { it.name.contains("calllog", ignoreCase = true) } ?: screens.firstOrNull()
        if (screen != null) {
            intent.setClassName(screen.packageName, screen.name)
        }
        runCatching { startActivity(intent) }.onFailure { toast(R.string.speed_dial_open_failed) }
    }

    private fun toast(messageRes: Int) = Toast.makeText(requireContext(), messageRes, Toast.LENGTH_SHORT).show()

    private companion object {
        const val NO_SLOT = -1
        const val STATE_PICK_SLOT = "speed_dial_pick_slot"
        const val STATE_FOCUS_SLOT = "speed_dial_focus_slot"
    }
}
