package com.mehmetmetintekin.gorevlialarm.data

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Sounds the user picked, copied into device-protected storage. The original may be deleted,
 * sit on a card, or be locked away until the first unlock after a restart; the copy always rings.
 */
class SoundLibrary(private val context: Context) {

    private val folder = File(context.createDeviceProtectedStorageContext().filesDir, "sounds")

    fun file(sound: CustomSound): File = File(folder, sound.file)

    /** Null when the file cannot be read or is too large to be an alarm sound. Not for the main thread. */
    fun copy(source: Uri): CustomSound? {
        folder.mkdirs()
        val target = File(folder, UUID.randomUUID().toString())
        val copied = try {
            context.contentResolver.openInputStream(source)?.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_BYTES) return@use false
                        output.write(buffer, 0, count)
                    }
                    total > 0
                }
            } ?: false
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
        if (!copied) {
            target.delete()
            return null
        }
        return CustomSound(target.name, titleOf(source))
    }

    /** Removes copies no alarm uses any more. */
    fun clean(used: List<CustomSound>) {
        val names = used.map { it.file }.toSet()
        folder.listFiles()?.filterNot { it.name in names }?.forEach { it.delete() }
    }

    private fun titleOf(source: Uri): String {
        val name = runCatching {
            context.contentResolver.query(source, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull() ?: runCatching { RingtoneManager.getRingtone(context, source)?.getTitle(context) }.getOrNull()
        return (name ?: "").substringBeforeLast('.').take(60)
    }

    private companion object {
        const val MAX_BYTES = 20 * 1024 * 1024L
    }
}
