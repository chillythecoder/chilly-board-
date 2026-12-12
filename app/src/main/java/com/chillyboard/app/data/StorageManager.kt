package com.chillyboard.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.chillyboard.app.audio.WavFile
import com.chillyboard.app.audio.WavInfo
import java.io.File
import java.io.IOException
import java.util.UUID

sealed class ImportResult {
    class Success(val entry: SoundEntry, val info: WavInfo) : ImportResult()
    class Failure(val name: String) : ImportResult()
}

/** Copies picked audio into app-private storage so the library never depends on URI grants. */
class StorageManager(private val context: Context) {

    private val dir = File(context.filesDir, "sounds").apply { mkdirs() }

    fun fileFor(entry: SoundEntry): File = File(dir, entry.fileName)

    fun importWav(uri: Uri, defaultVolume: Float): ImportResult {
        val name = displayName(uri)
        val id = UUID.randomUUID().toString()
        val target = File(dir, "$id.wav")
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open file")
            input.use { src -> target.outputStream().use { dst -> src.copyTo(dst) } }
            val info = WavFile.parse(target)
            ImportResult.Success(
                SoundEntry(
                    id = id,
                    name = name,
                    fileName = target.name,
                    durationMs = info.durationMs,
                    volume = defaultVolume,
                    loop = false,
                ),
                info,
            )
        } catch (e: Exception) {
            target.delete()
            ImportResult.Failure(name)
        }
    }

    fun delete(entry: SoundEntry) {
        fileFor(entry).delete()
    }

    fun deleteAll(entries: List<SoundEntry>) {
        entries.forEach { delete(it) }
    }

    private fun displayName(uri: Uri): String {
        val queried = try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        } catch (e: Exception) {
            null
        }
        val raw = (queried ?: uri.lastPathSegment ?: "Sound")
            .substringAfterLast('/')
            .substringAfterLast(':')
        return raw.substringBeforeLast('.', raw).trim().ifEmpty { "Sound" }.take(60)
    }
}
