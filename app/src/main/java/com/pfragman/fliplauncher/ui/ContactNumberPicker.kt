package com.pfragman.fliplauncher.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.calls.SpeedDialEntry

/**
 * Picks one phone number in the phone book. The picker lends that one row, whose name and number
 * are copied out, so the launcher never needs to read the phone book itself. Create it before the
 * fragment starts; [onPicked] gets null when nothing was picked.
 */
class ContactNumberPicker(private val fragment: Fragment, private val onPicked: (SpeedDialEntry?) -> Unit) {

    private val launcher = fragment.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val picked = result.data?.data.takeIf { result.resultCode == Activity.RESULT_OK }
        val entry = picked?.let { read(fragment.requireContext(), it) }
        if (picked != null && entry == null) {
            toast(R.string.speed_dial_pick_failed)
        }
        onPicked(entry)
    }

    fun pick() {
        runCatching { launcher.launch(Intent(Intent.ACTION_PICK).setType(Phone.CONTENT_TYPE)) }.onFailure {
            toast(R.string.speed_dial_open_failed)
            onPicked(null)
        }
    }

    private fun read(context: Context, picked: Uri): SpeedDialEntry? = runCatching {
        context.contentResolver
            .query(picked, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.TYPE, Phone.LABEL), null, null, null)
            ?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val number = cursor.getString(1)?.trim().orEmpty()
                if (number.isEmpty()) return@use null
                val label = Phone.getTypeLabel(context.resources, cursor.getInt(2), cursor.getString(3))?.toString()
                SpeedDialEntry(cursor.getString(0)?.takeIf { it.isNotBlank() } ?: number, number, label)
            }
    }.getOrNull()

    private fun toast(messageRes: Int) = Toast.makeText(fragment.requireContext(), messageRes, Toast.LENGTH_SHORT).show()
}
