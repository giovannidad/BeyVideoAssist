package com.beyvideoassist.player

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import com.beyvideoassist.assist.AudioChoice
import com.beyvideoassist.assist.RecordingInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Mono 16-bit audio. */
class Pcm(val samples: ShortArray, val rate: Int)

fun writeWav(file: File, pcm: Pcm) {
    val data = ByteBuffer.allocate(44 + pcm.samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
    data.put("RIFF".toByteArray()).putInt(36 + pcm.samples.size * 2).put("WAVEfmt ".toByteArray())
    data.putInt(16).putShort(1).putShort(1).putInt(pcm.rate).putInt(pcm.rate * 2).putShort(2).putShort(16)
    data.put("data".toByteArray()).putInt(pcm.samples.size * 2)
    data.asShortBuffer().put(pcm.samples)
    file.writeBytes(data.array())
}

/** Reads a file written by [writeWav]. */
fun readWav(file: File): Pcm {
    val data = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
    val rate = data.getInt(24)
    data.position(44)
    val samples = ShortArray(data.remaining() / 2)
    data.asShortBuffer().get(samples)
    return Pcm(samples, rate)
}

/**
 * Adds [source] into [target] (at [targetRate]) starting at [startMs], converting the sample rate.
 * What falls before the beginning or after the end of [target] is cut.
 */
fun mixInto(target: ShortArray, targetRate: Int, source: Pcm, startMs: Long) {
    if (source.samples.isEmpty()) return
    val offset = startMs * targetRate / 1000
    val length = source.samples.size.toLong() * targetRate / source.rate
    val from = maxOf(0L, -offset)
    val to = minOf(length, target.size - offset)
    val step = source.rate.toDouble() / targetRate
    for (i in from until to) {
        val pos = i * step
        val a = pos.toInt().coerceAtMost(source.samples.lastIndex)
        val b = (a + 1).coerceAtMost(source.samples.lastIndex)
        val value = source.samples[a] + (source.samples[b] - source.samples[a]) * (pos - a)
        val t = (offset + i).toInt()
        target[t] = (target[t] + value.toInt()).coerceIn(-32768, 32767).toShort()
    }
}

/** Builds the soundtrack of an assisted recording for a given [AudioChoice]. */
object AudioRender {
    private const val RATE = 44_100
    private val lock = Mutex()

    /** A WAV as long as the video, or null when the video's own audio is what must be heard. */
    suspend fun soundtrack(video: File, info: RecordingInfo, choice: AudioChoice): File? {
        if (choice == AudioChoice.AMBIENT) return null
        return lock.withLock {
            withContext(Dispatchers.IO) {
                val out = File(video.parentFile, "${video.nameWithoutExtension}_audio-${choice.name.lowercase()}.wav")
                if (out.length() > 44) return@withContext out
                val track = ShortArray((durationMs(video) * RATE / 1000).toInt())
                mixInto(track, RATE, readWav(RecordingInfo.countdownFile(video)), info.countdownStartMs)
                if (choice == AudioChoice.BOTH) {
                    decodeAudio(video)?.let { (pcm, startMs) -> mixInto(track, RATE, pcm, startMs) }
                }
                val part = File(out.parentFile, "${out.name}.part")
                writeWav(part, Pcm(track, RATE))
                check(part.renameTo(out)) { "rename failed" }
                out
            }
        }
    }

    private fun durationMs(video: File): Long {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(video.absolutePath)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong()
        } finally {
            r.release()
        }
    }

    /** The video's audio track as mono PCM with the time it starts at, or null if it has none. */
    private fun decodeAudio(video: File): Pair<Pcm, Long>? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(video.absolutePath)
            val index = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return null
            val format = extractor.getTrackFormat(index)
            extractor.selectTrack(index)
            val startMs = extractor.sampleTime.coerceAtLeast(0) / 1000
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(format, null, null, 0)
            codec.start()
            var samples = ShortArray(RATE * 10)
            var count = 0
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var idle = 0
            while (idle < 500) {
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(5_000)
                    if (i >= 0) {
                        val size = extractor.readSampleData(codec.getInputBuffer(i)!!, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(i, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 5_000)
                when {
                    o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        rate = codec.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = codec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    o >= 0 -> {
                        idle = 0
                        val buf = codec.getOutputBuffer(o)!!.order(ByteOrder.nativeOrder())
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        val shorts = buf.asShortBuffer()
                        val frames = shorts.remaining() / channels
                        if (count + frames > samples.size) samples = samples.copyOf(maxOf(samples.size * 2, count + frames))
                        for (f in 0 until frames) samples[count++] = shorts.get(f * channels)
                        codec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return Pcm(samples.copyOf(count), rate) to startMs
                    }
                    else -> idle++
                }
            }
            error("audio decoder stalled")
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            extractor.release()
        }
    }
}
