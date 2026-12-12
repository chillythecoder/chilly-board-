package com.chillyboard.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.EOFException
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap

/**
 * Mixes any number of WAV files at once. Every playing sound owns one streaming AudioTrack fed by
 * its own thread, so volume, loop and stop act on that sound immediately and the system mixer
 * combines them. Audio is streamed from disk in small chunks, keeping memory use flat.
 */
class AudioEngine(context: Context) {

    private val audioManager =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val voices = ConcurrentHashMap<String, Voice>()

    private val _playing = MutableStateFlow<Set<String>>(emptySet())
    val playing: StateFlow<Set<String>> = _playing.asStateFlow()

    /** Emits the id of a sound whose playback could not start. */
    val errors = MutableSharedFlow<String>(extraBufferCapacity = 8)

    @Volatile private var master = 1f
    @Volatile private var duck = 1f
    @Volatile private var lowLatency = true
    private var focusRequest: AudioFocusRequest? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> stopAll()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> setDuck(0.3f)
            AudioManager.AUDIOFOCUS_GAIN -> setDuck(1f)
        }
    }

    fun setMasterVolume(value: Float) {
        master = value.coerceIn(0f, 1f)
        voices.values.forEach { it.applyGain() }
    }

    fun setLowLatency(enabled: Boolean) {
        lowLatency = enabled
    }

    private fun setDuck(value: Float) {
        duck = value
        voices.values.forEach { it.applyGain() }
    }

    fun play(id: String, file: File, info: WavInfo, volume: Float, loop: Boolean) {
        voices.remove(id)?.requestStop()
        requestFocus()
        val voice = Voice(id, file, info, volume, loop)
        voices[id] = voice
        publish()
        voice.start()
    }

    fun stop(id: String) {
        voices.remove(id)?.requestStop()
        publish()
        releaseFocusIfIdle()
    }

    fun stopAll() {
        val all = voices.values.toList()
        voices.clear()
        all.forEach { it.requestStop() }
        publish()
        releaseFocusIfIdle()
    }

    fun setVolume(id: String, volume: Float) {
        voices[id]?.let {
            it.volume = volume
            it.applyGain()
        }
    }

    fun setLoop(id: String, loop: Boolean) {
        voices[id]?.loop = loop
    }

    fun release() {
        stopAll()
    }

    @Synchronized
    private fun publish() {
        _playing.value = voices.keys.toSet()
    }

    private fun onVoiceEnded(voice: Voice) {
        voices.remove(voice.id, voice)
        publish()
        releaseFocusIfIdle()
    }

    @Synchronized
    private fun requestFocus() {
        if (focusRequest != null) return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusListener, mainHandler)
            .build()
        // Playback proceeds regardless of the result: a soundboard should never be blocked by focus.
        audioManager.requestAudioFocus(request)
        focusRequest = request
    }

    private fun releaseFocusIfIdle() {
        mainHandler.post {
            synchronized(this) {
                if (voices.isEmpty()) {
                    focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                    focusRequest = null
                    duck = 1f
                }
            }
        }
    }

    private inner class Voice(
        val id: String,
        private val file: File,
        private val info: WavInfo,
        @Volatile var volume: Float,
        @Volatile var loop: Boolean,
    ) : Runnable {

        @Volatile private var stopFlag = false
        @Volatile private var track: AudioTrack? = null

        fun start() {
            Thread(this, "chilly-voice").start()
        }

        fun gain(): Float = (volume * master * duck).coerceIn(0f, 1f)

        fun applyGain() {
            try {
                track?.setVolume(gain())
            } catch (_: Exception) {
            }
        }

        fun requestStop() {
            stopFlag = true
            try {
                track?.pause()
                track?.flush()
            } catch (_: Exception) {
            }
        }

        override fun run() {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            var localTrack: AudioTrack? = null
            var raf: RandomAccessFile? = null
            try {
                val outCh = info.outChannels
                val mask = if (outCh == 2) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
                val minBuf = AudioTrack.getMinBufferSize(info.sampleRate, mask, AudioFormat.ENCODING_PCM_16BIT)
                if (minBuf <= 0) throw IllegalStateException("Unsupported output format")
                val bufBytes = minBuf * if (lowLatency) 2 else 4
                val built = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(info.sampleRate)
                            .setChannelMask(mask)
                            .build()
                    )
                    .setBufferSizeInBytes(bufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setPerformanceMode(
                        if (lowLatency) AudioTrack.PERFORMANCE_MODE_LOW_LATENCY
                        else AudioTrack.PERFORMANCE_MODE_NONE
                    )
                    .build()
                localTrack = built
                if (built.state != AudioTrack.STATE_INITIALIZED) throw IllegalStateException("Track not ready")
                track = built
                built.setVolume(gain())
                if (stopFlag) return

                raf = RandomAccessFile(file, "r")
                val frameBytes = info.inFrameBytes
                val framesPerChunk = 1024
                val inBuf = ByteArray(framesPerChunk * frameBytes)
                val outBuf = ShortArray(framesPerChunk * outCh)
                var remaining = info.dataBytes
                var progressed = false
                var written = 0L
                raf.seek(info.dataOffset)
                built.play()

                while (!stopFlag) {
                    var read = 0
                    if (remaining >= frameBytes) {
                        val want = minOf(inBuf.size.toLong(), remaining).toInt()
                        try {
                            raf.readFully(inBuf, 0, want)
                            read = want
                        } catch (_: EOFException) {
                            read = 0
                        }
                    }
                    if (read < frameBytes) {
                        if (loop && progressed) {
                            raf.seek(info.dataOffset)
                            remaining = info.dataBytes
                            progressed = false
                            continue
                        }
                        break
                    }
                    val frames = read / frameBytes
                    remaining -= frames.toLong() * frameBytes
                    WavFile.convert(info, inBuf, frames, outBuf)
                    val total = frames * outCh
                    var off = 0
                    while (off < total && !stopFlag) {
                        val w = built.write(outBuf, off, total - off)
                        if (w < 0) {
                            stopFlag = true
                            throw IllegalStateException("Write failed")
                        }
                        off += w
                    }
                    written += frames
                    progressed = true
                }

                if (!stopFlag) {
                    built.stop()
                    val deadline = SystemClock.uptimeMillis() + 3000
                    while (!stopFlag &&
                        (built.playbackHeadPosition.toLong() and 0xFFFFFFFFL) < written &&
                        SystemClock.uptimeMillis() < deadline
                    ) {
                        Thread.sleep(10)
                    }
                }
            } catch (e: Exception) {
                if (!stopFlag) errors.tryEmit(id)
            } finally {
                track = null
                try {
                    localTrack?.pause()
                } catch (_: Exception) {
                }
                try {
                    localTrack?.release()
                } catch (_: Exception) {
                }
                try {
                    raf?.close()
                } catch (_: Exception) {
                }
                onVoiceEnded(this)
            }
        }
    }
}
