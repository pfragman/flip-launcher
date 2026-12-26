package com.pfragman.fliplauncher.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.InputStream
import java.io.OutputStream

/** Reading what the user picked in the phone's file picker. */
object PickedFile {
    private const val BUFFER_BYTES = 16 * 1024

    /** The file's name as the picker shows it; null when its provider does not tell. */
    fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull()

    /** The bytes copied, or null as soon as there are more than [maxBytes]. */
    fun copyLimited(input: InputStream, output: OutputStream, maxBytes: Long): Long? {
        val buffer = ByteArray(BUFFER_BYTES)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) {
                return total
            }
            total += read
            if (total > maxBytes) {
                return null
            }
            output.write(buffer, 0, read)
        }
    }
}
