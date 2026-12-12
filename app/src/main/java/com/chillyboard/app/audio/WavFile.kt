package com.chillyboard.app.audio

import java.io.File
import java.io.RandomAccessFile

class WavFormatException(message: String) : Exception(message)

class WavInfo(
    val dataOffset: Long,
    val dataBytes: Long,
    val sampleRate: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val isFloat: Boolean,
) {
    val bytesPerSample: Int get() = bitsPerSample / 8
    val inFrameBytes: Int get() = bytesPerSample * channels
    /** Output channel count after reduction to mono or stereo. */
    val outChannels: Int get() = if (channels >= 2) 2 else 1
    val totalFrames: Long get() = dataBytes / inFrameBytes
    val durationMs: Long get() = totalFrames * 1000L / sampleRate
}

/** Minimal PCM / IEEE-float WAV parser and converter to 16-bit PCM. */
object WavFile {

    fun parse(file: File): WavInfo {
        RandomAccessFile(file, "r").use { raf ->
            val length = raf.length()
            if (length < 44) throw WavFormatException("File too small")
            val head = ByteArray(12)
            raf.readFully(head)
            if (ascii(head, 0) != "RIFF" || ascii(head, 8) != "WAVE") {
                throw WavFormatException("Not a RIFF/WAVE file")
            }
            var haveFmt = false
            var tag = 0
            var channels = 0
            var rate = 0
            var bits = 0
            var pos = 12L
            val chunkHead = ByteArray(8)
            while (pos + 8 <= length) {
                raf.seek(pos)
                raf.readFully(chunkHead)
                val id = ascii(chunkHead, 0)
                val size = le32(chunkHead, 4)
                val body = pos + 8
                if (id == "fmt ") {
                    if (size < 16) throw WavFormatException("Bad fmt chunk")
                    val n = minOf(size, 40L).toInt()
                    val f = ByteArray(n)
                    raf.seek(body)
                    raf.readFully(f)
                    tag = le16(f, 0)
                    channels = le16(f, 2)
                    rate = le32(f, 4).toInt()
                    bits = le16(f, 14)
                    if (tag == 0xFFFE && n >= 26) tag = le16(f, 24)
                    haveFmt = true
                } else if (id == "data") {
                    if (!haveFmt) throw WavFormatException("Data before format")
                    val available = length - body
                    var bytes = size
                    if (bytes > available || size == 0xFFFFFFFFL) bytes = available
                    return validate(body, bytes, tag, channels, rate, bits)
                }
                pos = body + size + (size and 1L)
            }
            throw WavFormatException("No audio data")
        }
    }

    private fun validate(offset: Long, bytes: Long, tag: Int, channels: Int, rate: Int, bits: Int): WavInfo {
        val isFloat = tag == 3
        if (tag != 1 && tag != 3) throw WavFormatException("Unsupported encoding")
        if (isFloat && bits != 32) throw WavFormatException("Unsupported float depth")
        if (bits != 8 && bits != 16 && bits != 24 && bits != 32) throw WavFormatException("Unsupported bit depth")
        if (channels !in 1..8) throw WavFormatException("Unsupported channel count")
        if (rate !in 4000..192000) throw WavFormatException("Unsupported sample rate")
        val frameBytes = channels * (bits / 8)
        val usable = bytes - (bytes % frameBytes)
        if (usable <= 0) throw WavFormatException("No audio data")
        return WavInfo(offset, usable, rate, channels, bits, isFloat)
    }

    /** Converts [frames] frames from [src] into interleaved 16-bit samples in [dst]. */
    fun convert(info: WavInfo, src: ByteArray, frames: Int, dst: ShortArray) {
        val outCh = info.outChannels
        val bps = info.bytesPerSample
        val frameBytes = info.inFrameBytes
        var o = 0
        for (f in 0 until frames) {
            val base = f * frameBytes
            for (c in 0 until outCh) {
                dst[o++] = sample(info, src, base + c * bps)
            }
        }
    }

    private fun sample(info: WavInfo, b: ByteArray, p: Int): Short {
        if (info.isFloat) {
            val bits = (b[p].toInt() and 0xFF) or
                ((b[p + 1].toInt() and 0xFF) shl 8) or
                ((b[p + 2].toInt() and 0xFF) shl 16) or
                (b[p + 3].toInt() shl 24)
            val f = Float.fromBits(bits)
            val clamped = if (f.isNaN()) 0f else f.coerceIn(-1f, 1f)
            return (clamped * 32767f).toInt().toShort()
        }
        return when (info.bytesPerSample) {
            1 -> (((b[p].toInt() and 0xFF) - 128) shl 8).toShort()
            2 -> ((b[p].toInt() and 0xFF) or (b[p + 1].toInt() shl 8)).toShort()
            3 -> ((b[p + 1].toInt() and 0xFF) or (b[p + 2].toInt() shl 8)).toShort()
            else -> ((b[p + 2].toInt() and 0xFF) or (b[p + 3].toInt() shl 8)).toShort()
        }
    }

    private fun ascii(b: ByteArray, o: Int) = String(b, o, 4, Charsets.US_ASCII)

    private fun le16(b: ByteArray, o: Int): Int =
        (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)

    private fun le32(b: ByteArray, o: Int): Long =
        (b[o].toLong() and 0xFF) or
            ((b[o + 1].toLong() and 0xFF) shl 8) or
            ((b[o + 2].toLong() and 0xFF) shl 16) or
            ((b[o + 3].toLong() and 0xFF) shl 24)
}
