package com.beyvideoassist.assist

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.beyvideoassist.player.Pcm
import com.beyvideoassist.player.writeWav
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

/**
 * The spoken countdown, as one block of audio: a word every second, the last one being "Lancio!".
 * Each word is synthesised by the phone's text-to-speech and trimmed, so we know exactly where
 * the L begins and the O ends. Without a usable voice it falls back to beeps.
 */
class Countdown(private val pcm: ShortArray, private val sampleRate: Int, val window: LaunchWindow) {
    private var track: AudioTrack? = null

    fun writeWav(file: File) = writeWav(file, Pcm(pcm, sampleRate))

    fun play() {
        stop()
        track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                )
                .setAudioFormat(
                    AudioFormat.Builder().setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build().apply { write(pcm, 0, pcm.size); play() }
        }.onFailure { Log.e("Countdown", "playback failed", it) }.getOrNull()
    }

    fun stop() {
        track?.let { runCatching { it.stop() }; it.release() }
        track = null
    }
}

object CountdownAudio {
    const val STEP_MS = 1000L

    suspend fun create(context: Context, words: List<String>): Countdown {
        var spoken: Pair<List<ShortArray>, Int>? = null
        // A cold speech engine often fails its first request: try twice before using beeps.
        for (attempt in 1..2) {
            try {
                spoken = synthesize(context, words)
                Log.i("Countdown", "voice ready (attempt $attempt)")
                break
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Countdown", "speech attempt $attempt failed", e)
                delay(700)
            }
        }
        return withContext(Dispatchers.Default) {
            if (spoken != null) mix(spoken.first, spoken.second) else mix(beeps(words.size), 22050)
        }
    }

    private fun mix(clips: List<ShortArray>, rate: Int): Countdown {
        val step = (rate * STEP_MS / 1000).toInt()
        val last = clips.lastIndex
        val pcm = ShortArray(step * last + clips[last].size)
        clips.forEachIndexed { i, clip ->
            // Every word but the last has to fit in its second.
            val length = if (i == last) clip.size else minOf(clip.size, step)
            clip.copyInto(pcm, i * step, 0, length)
        }
        val start = last * STEP_MS
        return Countdown(pcm, rate, LaunchWindow(start, start + clips[last].size * 1000L / rate))
    }

    private fun beeps(count: Int, rate: Int = 22050): List<ShortArray> = List(count) { i ->
        val last = i == count - 1
        val hz = if (last) 1320.0 else 880.0
        ShortArray(rate * (if (last) 600 else 150) / 1000) { n ->
            (sin(2 * Math.PI * hz * n / rate) * 20000).toInt().toShort()
        }
    }

    private suspend fun synthesize(context: Context, words: List<String>): Pair<List<ShortArray>, Int> {
        val init = CompletableDeferred<Int>()
        val tts = withContext(Dispatchers.Main) { TextToSpeech(context.applicationContext) { init.complete(it) } }
        try {
            check(withTimeoutOrNull(4000) { init.await() } == TextToSpeech.SUCCESS) { "no TTS engine" }
            val locale = context.resources.configuration.locales[0]
            val language = if (locale.language == "it") Locale.ITALIAN else Locale.ENGLISH
            check(tts.setLanguage(language) >= TextToSpeech.LANG_AVAILABLE) { "no voice for $language" }
            val pending = HashMap<String, CompletableDeferred<Boolean>>()
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String) = Unit
                override fun onDone(id: String) { synchronized(pending) { pending[id] }?.complete(true) }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String) { synchronized(pending) { pending[id] }?.complete(false) }
            })
            var rate = 0
            val clips = words.mapIndexed { i, word ->
                val id = "w$i"
                val done = CompletableDeferred<Boolean>()
                synchronized(pending) { pending[id] = done }
                val file = File(context.cacheDir, "countdown_$i.wav")
                try {
                    check(tts.synthesizeToFile(word, Bundle(), file, id) == TextToSpeech.SUCCESS) { "synthesis refused" }
                    check(withTimeoutOrNull(5000) { done.await() } == true) { "synthesis failed" }
                    val (samples, r) = withContext(Dispatchers.IO) { readWav(file.readBytes()) }
                    check(rate == 0 || rate == r) { "mixed sample rates" }
                    rate = r
                    trim(samples)
                } finally {
                    file.delete()
                }
            }
            return clips to rate
        } finally {
            tts.shutdown()
        }
    }

    private fun readWav(bytes: ByteArray): Pair<ShortArray, Int> {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12
        var rate = 0
        var channels = 1
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4)
            val declared = buf.getInt(pos + 4)
            val body = pos + 8
            if (id == "fmt ") {
                channels = buf.getShort(body + 2).toInt()
                rate = buf.getInt(body + 4)
                check(buf.getShort(body + 14).toInt() == 16) { "not 16-bit audio" }
            } else if (id == "data") {
                val size = if (declared <= 0 || body + declared > bytes.size) bytes.size - body else declared
                val frames = size / (2 * channels)
                return ShortArray(frames) { buf.getShort(body + it * 2 * channels) } to rate
            }
            pos = body + declared + (declared and 1)
        }
        error("no audio data")
    }

    private fun trim(samples: ShortArray): ShortArray {
        val first = samples.indexOfFirst { abs(it.toInt()) > 600 }
        val last = samples.indexOfLast { abs(it.toInt()) > 600 }
        check(first in 0 until last) { "silent clip" }
        return samples.copyOfRange(first, last + 1)
    }
}
