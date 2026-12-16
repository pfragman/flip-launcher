package com.pfragman.fliplauncher.ui

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.clock.ClockTypefaces
import com.pfragman.fliplauncher.data.SettingsRepository
import java.io.File

/**
 * Lets the user pick a .ttf/.otf anywhere on the phone. The file is copied into app storage
 * once, so no lasting access to the source is kept. Must be created before the fragment starts.
 */
class ClockFontPicker(
    private val fragment: Fragment,
    private val settings: SettingsRepository,
    private val onChanged: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private val picker = fragment.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { importInBackground(it) }
    }

    fun pick() {
        // Pickers rarely know font mime types, so accept anything and validate after copying.
        runCatching { picker.launch(arrayOf("*/*")) }
            .onFailure { showToast(R.string.settings_wallpaper_picker_failed) }
    }

    fun currentFileName(): String? {
        return settings.getClockSettings().customFontPath?.let { File(it).takeIf(File::isFile) }?.let { file ->
            settings.getClockFontDisplayName() ?: file.name
        }
    }

    private fun importInBackground(uri: Uri) {
        val context = fragment.requireContext().applicationContext
        Thread {
            val target = File(File(context.filesDir, FONT_DIR).apply { mkdirs() }, FONT_FILE)
            val copied = copyFont(uri, target)
            val valid = copied && ClockTypefaces.loadFile(target.absolutePath) != null
            if (!valid) {
                target.delete()
            }
            val displayName = if (valid) queryDisplayName(uri) else null
            mainHandler.post { onImported(if (valid) target else null, displayName) }
        }.start()
    }

    private fun copyFont(uri: Uri, target: File): Boolean {
        val resolver = fragment.requireContext().applicationContext.contentResolver
        return runCatching {
            resolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> copyLimited(input, output) }
            } ?: false
        }.getOrDefault(false)
    }

    private fun copyLimited(input: java.io.InputStream, output: java.io.OutputStream): Boolean {
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return total > 0
            total += read
            if (total > MAX_FONT_BYTES) return false
            output.write(buffer, 0, read)
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        val resolver = fragment.requireContext().applicationContext.contentResolver
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()
    }

    private fun onImported(file: File?, displayName: String?) {
        if (!fragment.isAdded) {
            return
        }
        if (file == null) {
            showToast(R.string.settings_clock_font_invalid)
            return
        }
        val current = settings.getClockSettings()
        settings.setClockSettings(current.copy(fontFamily = ClockTypefaces.CUSTOM, customFontPath = file.absolutePath))
        settings.setClockFontDisplayName(displayName)
        onChanged()
    }

    private fun showToast(messageRes: Int) {
        if (fragment.isAdded) {
            Toast.makeText(fragment.requireContext(), messageRes, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val FONT_DIR = "fonts"
        private const val FONT_FILE = "clock_font.ttf"
        private const val MAX_FONT_BYTES = 16L * 1024 * 1024
    }
}
