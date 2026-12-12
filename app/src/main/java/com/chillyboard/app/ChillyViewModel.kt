package com.chillyboard.app

import android.app.Application
import android.net.Uri
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chillyboard.app.audio.AudioEngine
import com.chillyboard.app.audio.MicMeter
import com.chillyboard.app.audio.WavFile
import com.chillyboard.app.audio.WavInfo
import com.chillyboard.app.data.AppSettings
import com.chillyboard.app.data.ImportResult
import com.chillyboard.app.data.SettingsStore
import com.chillyboard.app.data.SoundEntry
import com.chillyboard.app.data.SoundLibrary
import com.chillyboard.app.data.StorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class ChillyViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = StorageManager(app)
    private val library = SoundLibrary(File(app.filesDir, "library.json"))
    private val settingsStore = SettingsStore(app)
    private val infoCache = ConcurrentHashMap<String, WavInfo>()

    val engine = AudioEngine(app)
    val mic = MicMeter(app)

    val settings: StateFlow<AppSettings> = settingsStore.settings
    val allSounds: StateFlow<List<SoundEntry>> = library.sounds
    val playing: StateFlow<Set<String>> = engine.playing

    val query = MutableStateFlow("")
    val importing = MutableStateFlow(false)
    val typing = MutableStateFlow(false)
    val capturingShortcutFor = MutableStateFlow<String?>(null)
    val micPermission = MutableStateFlow(mic.hasPermission())
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)

    val visibleSounds: StateFlow<List<SoundEntry>> = combine(library.sounds, query) { list, q ->
        val t = q.trim()
        if (t.isEmpty()) list else list.filter { it.name.contains(t, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var micPrompted: Boolean
        get() = settingsStore.micPrompted
        set(value) {
            settingsStore.micPrompted = value
        }

    init {
        engine.setMasterVolume(settings.value.masterVolume)
        engine.setLowLatency(settings.value.lowLatency)
        viewModelScope.launch(Dispatchers.IO) { library.load() }
        viewModelScope.launch {
            engine.errors.collect { id ->
                val name = library.get(id)?.name ?: "Sound"
                messages.tryEmit("\"$name\" could not be played")
            }
        }
    }

    fun postMessage(text: String) {
        messages.tryEmit(text)
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun setTyping(value: Boolean) {
        typing.value = value
    }

    // Playback

    fun play(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val entry = library.get(id) ?: return@launch
            val file = storage.fileFor(entry)
            if (!file.exists()) {
                messages.tryEmit("The file for \"${entry.name}\" is missing. Remove it and import it again.")
                return@launch
            }
            val info = try {
                infoCache[id] ?: WavFile.parse(file).also { infoCache[id] = it }
            } catch (e: Exception) {
                messages.tryEmit("\"${entry.name}\" is not a playable WAV file")
                return@launch
            }
            engine.play(id, file, info, entry.volume, entry.loop)
        }
    }

    fun stop(id: String) = engine.stop(id)

    fun stopAll() = engine.stopAll()

    fun toggle(id: String) {
        if (engine.playing.value.contains(id)) stop(id) else play(id)
    }

    // Per-sound edits

    fun setVolume(id: String, volume: Float) {
        library.update(id) { it.copy(volume = volume) }
        engine.setVolume(id, volume)
    }

    fun setLoop(id: String, loop: Boolean) {
        library.update(id) { it.copy(loop = loop) }
        engine.setLoop(id, loop)
        persist()
    }

    fun rename(id: String, name: String) {
        val clean = name.trim().take(60)
        if (clean.isEmpty()) return
        library.update(id) { it.copy(name = clean) }
        persist()
    }

    fun delete(id: String) {
        engine.stop(id)
        infoCache.remove(id)
        val removed = library.remove(id)
        viewModelScope.launch(Dispatchers.IO) {
            removed?.let { storage.delete(it) }
            library.save()
        }
    }

    fun clearLibrary() {
        engine.stopAll()
        infoCache.clear()
        val removed = library.clear()
        viewModelScope.launch(Dispatchers.IO) {
            storage.deleteAll(removed)
            library.save()
        }
    }

    fun persist() {
        viewModelScope.launch(Dispatchers.IO) { library.save() }
    }

    // Import

    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            importing.value = true
            var added = 0
            var failed = 0
            for (uri in uris) {
                when (val result = storage.importWav(uri, settings.value.defaultVolume)) {
                    is ImportResult.Success -> {
                        library.add(result.entry)
                        infoCache[result.entry.id] = result.info
                        added++
                    }
                    is ImportResult.Failure -> failed++
                }
            }
            library.save()
            importing.value = false
            val parts = mutableListOf<String>()
            if (added > 0) parts += if (added == 1) "Added 1 sound" else "Added $added sounds"
            if (failed > 0) {
                parts += if (failed == 1) "1 file could not be imported (PCM WAV required)"
                else "$failed files could not be imported (PCM WAV required)"
            }
            messages.tryEmit(parts.joinToString(". "))
        }
    }

    // Shortcuts

    fun startCapture(id: String) {
        capturingShortcutFor.value = id
    }

    fun cancelCapture() {
        capturingShortcutFor.value = null
    }

    fun clearShortcut(id: String) {
        library.update(id) { it.copy(shortcutKeyCode = 0) }
        persist()
    }

    /** Returns true when the key was consumed by the capture overlay. */
    fun captureKey(code: Int): Boolean {
        val id = capturingShortcutFor.value ?: return false
        if (code == KeyEvent.KEYCODE_UNKNOWN || code in reservedKeys) return false
        if (code == KeyEvent.KEYCODE_ESCAPE) {
            cancelCapture()
            return true
        }
        library.sounds.value
            .filter { it.shortcutKeyCode == code && it.id != id }
            .forEach { other -> library.update(other.id) { it.copy(shortcutKeyCode = 0) } }
        library.update(id) { it.copy(shortcutKeyCode = code) }
        capturingShortcutFor.value = null
        persist()
        return true
    }

    fun handleShortcut(code: Int): Boolean {
        val entry = library.sounds.value.firstOrNull { it.shortcutKeyCode == code } ?: return false
        toggle(entry.id)
        return true
    }

    // Settings

    fun setMasterVolume(value: Float) {
        settingsStore.update { it.copy(masterVolume = value) }
        engine.setMasterVolume(value)
    }

    fun setDefaultVolume(value: Float) = settingsStore.update { it.copy(defaultVolume = value) }

    fun setGridColumns(value: Int) = settingsStore.update { it.copy(gridColumns = value.coerceIn(2, 5)) }

    fun setLowLatency(value: Boolean) {
        settingsStore.update { it.copy(lowLatency = value) }
        engine.setLowLatency(value)
    }

    fun setStopWhenPaused(value: Boolean) = settingsStore.update { it.copy(stopWhenPaused = value) }

    fun refreshMicPermission() {
        micPermission.value = mic.hasPermission()
    }

    fun onActivityStop(changingConfiguration: Boolean) {
        mic.stop()
        if (!changingConfiguration && settings.value.stopWhenPaused) engine.stopAll()
    }

    override fun onCleared() {
        engine.release()
        mic.stop()
        super.onCleared()
    }

    private companion object {
        val reservedKeys = setOf(
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_APP_SWITCH,
            KeyEvent.KEYCODE_POWER,
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE,
        )
    }
}
