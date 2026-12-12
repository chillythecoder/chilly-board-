package com.chillyboard.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Persistent list of imported sounds, stored as JSON in app-private storage. */
class SoundLibrary(private val file: File) {

    private val _sounds = MutableStateFlow<List<SoundEntry>>(emptyList())
    val sounds: StateFlow<List<SoundEntry>> = _sounds.asStateFlow()

    fun load() {
        val loaded = try {
            if (!file.exists()) {
                emptyList()
            } else {
                val array = JSONArray(file.readText())
                (0 until array.length()).map { i ->
                    val o = array.getJSONObject(i)
                    SoundEntry(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        fileName = o.getString("fileName"),
                        durationMs = o.optLong("durationMs", 0L),
                        volume = o.optDouble("volume", 0.8).toFloat().coerceIn(0f, 1f),
                        loop = o.optBoolean("loop", false),
                        shortcutKeyCode = o.optInt("shortcutKeyCode", 0),
                    )
                }
            }
        } catch (e: Exception) {
            runCatching { file.renameTo(File(file.parentFile, file.name + ".corrupt")) }
            emptyList()
        }
        _sounds.value = loaded
    }

    fun get(id: String): SoundEntry? = _sounds.value.firstOrNull { it.id == id }

    fun add(entry: SoundEntry) = _sounds.update { it + entry }

    fun update(id: String, transform: (SoundEntry) -> SoundEntry) =
        _sounds.update { list -> list.map { if (it.id == id) transform(it) else it } }

    fun remove(id: String): SoundEntry? {
        val existing = get(id)
        _sounds.update { list -> list.filterNot { it.id == id } }
        return existing
    }

    fun clear(): List<SoundEntry> {
        val old = _sounds.value
        _sounds.value = emptyList()
        return old
    }

    @Synchronized
    fun save() {
        val array = JSONArray()
        _sounds.value.forEach { e ->
            array.put(
                JSONObject()
                    .put("id", e.id)
                    .put("name", e.name)
                    .put("fileName", e.fileName)
                    .put("durationMs", e.durationMs)
                    .put("volume", e.volume.toDouble())
                    .put("loop", e.loop)
                    .put("shortcutKeyCode", e.shortcutKeyCode)
            )
        }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(array.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(array.toString())
            tmp.delete()
        }
    }
}
