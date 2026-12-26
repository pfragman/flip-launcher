package com.pfragman.fliplauncher.ui

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.IconSettings
import com.pfragman.fliplauncher.icons.CustomIconPacks
import com.pfragman.fliplauncher.icons.IconPacks

/**
 * Lets the user pick a .zip of pictures as an icon pack of their own, next to the ones already
 * there. It is unpacked into app storage once and then used as the pack. Must be created before the fragment starts.
 */
class IconPackFilePicker(private val fragment: Fragment, private val onChanged: () -> Unit) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private val picker = fragment.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(::importInBackground)
    }

    fun pick() {
        // Pickers disagree on the mime type of a .zip, so accept anything and check after unpacking.
        runCatching { picker.launch(arrayOf("*/*")) }
            .onFailure { showToast(R.string.settings_wallpaper_picker_failed) }
    }

    private fun importInBackground(uri: Uri) {
        val context = fragment.requireContext().applicationContext
        Thread {
            val name = displayName(uri)?.substringBeforeLast('.')
            val packId = runCatching {
                context.contentResolver.openInputStream(uri)?.use { CustomIconPacks.import(context, it, name) }
            }.getOrNull()
            mainHandler.post {
                if (packId != null) {
                    IconSettings(context).packPackage = packId
                    IconPacks.customPackChanged(packId)
                    onChanged()
                } else {
                    showToast(R.string.settings_icon_pack_file_invalid)
                }
            }
        }.start()
    }

    private fun displayName(uri: Uri): String? {
        val resolver = fragment.requireContext().applicationContext.contentResolver
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()
    }

    private fun showToast(messageRes: Int) {
        if (fragment.isAdded) {
            ShortMessage.show(fragment.requireContext(), messageRes)
        }
    }
}
