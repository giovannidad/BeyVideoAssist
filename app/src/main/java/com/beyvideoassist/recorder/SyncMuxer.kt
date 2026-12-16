package com.beyvideoassist.recorder

import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/**
 * Thread-safe wrapper around MediaMuxer, fed by the video and the audio encoder threads.
 *
 * Samples are buffered until both track formats are known and the first video frame has arrived.
 * All timestamps are then rebased on that first video frame, so the file starts at 0 and
 * audio captured before the first frame is dropped.
 */
class SyncMuxer(file: File, orientationHint: Int, private var hasAudio: Boolean) {

    private companion object { const val MAX_PENDING = 480 }

    private class Pending(val video: Boolean, val data: ByteBuffer, val ptsUs: Long, val flags: Int)

    private val muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private var videoTrack = -1
    private var audioTrack = -1
    private var started = false
    private var released = false
    private var baseUs = -1L
    private var lastAudioUs = -1L
    private val pending = ArrayList<Pending>()
    private val info = MediaCodec.BufferInfo()

    var videoSamples = 0
        private set

    /** Encoder timestamp of the file's first frame, or -1 before it arrived. */
    val firstFrameUs: Long
        @Synchronized get() = baseUs

    init {
        muxer.setOrientationHint(orientationHint)
    }

    @Synchronized
    fun addTrack(format: MediaFormat, video: Boolean) {
        if (released || started) return // e.g. audio that shows up after it was given up
        if (video) videoTrack = muxer.addTrack(format) else audioTrack = muxer.addTrack(format)
        startIfComplete()
    }

    /** The microphone is not delivering: go on with the video only. */
    @Synchronized
    fun dropAudio() {
        if (started) return
        hasAudio = false
        startIfComplete()
    }

    private fun startIfComplete() {
        if (videoTrack >= 0 && (!hasAudio || audioTrack >= 0)) {
            muxer.start()
            started = true
            flush()
        }
    }

    @Synchronized
    fun write(video: Boolean, buffer: ByteBuffer, bufferInfo: MediaCodec.BufferInfo) {
        if (released || bufferInfo.size <= 0) return // an encoder thread may still be late
        if (!video && started && audioTrack < 0) return
        // Frames waiting for the audio track are kept in RAM: do not let them pile up.
        if (!started && pending.size >= MAX_PENDING) dropAudio()
        if (video && baseUs < 0) baseUs = bufferInfo.presentationTimeUs
        buffer.position(bufferInfo.offset)
        buffer.limit(bufferInfo.offset + bufferInfo.size)
        if (!started || baseUs < 0) {
            val copy = ByteBuffer.allocateDirect(bufferInfo.size)
            copy.put(buffer)
            copy.flip()
            pending.add(Pending(video, copy, bufferInfo.presentationTimeUs, bufferInfo.flags))
            return
        }
        if (pending.isNotEmpty()) flush()
        writeNow(video, buffer, bufferInfo.presentationTimeUs, bufferInfo.flags)
    }

    private fun flush() {
        if (!started || baseUs < 0) return
        for (p in pending) writeNow(p.video, p.data, p.ptsUs, p.flags)
        pending.clear()
    }

    private fun writeNow(video: Boolean, data: ByteBuffer, ptsUs: Long, flags: Int) {
        val rebased = ptsUs - baseUs
        if (rebased < 0) return // audio captured before the first video frame
        if (!video) {
            if (rebased <= lastAudioUs) return
            lastAudioUs = rebased
        }
        info.set(data.position(), data.remaining(), rebased, flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM.inv())
        muxer.writeSampleData(if (video) videoTrack else audioTrack, data, info)
        if (video) videoSamples++
    }

    /** Returns true if the file contains at least one video frame. */
    @Synchronized
    fun finish(): Boolean {
        var ok = false
        dropAudio() // no audio arrived at all: keep the video anyway
        try {
            if (started) {
                flush()
                muxer.stop()
                ok = videoSamples > 0
            }
        } catch (_: Exception) {
            ok = false
        } finally {
            released = true
            runCatching { muxer.release() }
        }
        return ok
    }
}
