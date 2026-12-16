package com.beyvideoassist.recorder

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraConstrainedHighSpeedCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.Range
import android.view.Surface
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Records one video with the rear camera at the best frame rate the device offers.
 *
 * Pipeline: Camera2 (high-speed session when available) -> hardware H.264 encoder input surface,
 * microphone -> AAC encoder, both -> MP4 muxer. The encoder uses short keyframe intervals so the
 * player can seek to any frame almost instantly.
 *
 * One instance = one camera session = at most one recording. Lifecycle:
 * [open] -> (onReady) -> [startRecording] -> [stopRecording] -> (onFinished). [close] at any time.
 */
class VideoRecorder(
    context: Context,
    val config: CaptureConfig,
    private val outputFile: File,
    private val recordAudio: Boolean,
) {
    interface Listener {
        fun onReady()
        fun onError(message: String)
    }

    private val appContext = context.applicationContext
    private val cameraManager = appContext.getSystemService(CameraManager::class.java)
    private val cameraHandler = sharedCameraHandler
    private val mainHandler = Handler(Looper.getMainLooper())

    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var previewSurface: Surface? = null
    private var videoEncoder: MediaCodec? = null
    private var encoderSurface: Surface? = null
    @Volatile private var muxer: SyncMuxer? = null
    private var videoThread: Thread? = null
    private var audioThread: Thread? = null

    @Volatile private var audioStop = false
    private val trackLock = Any()
    @Volatile private var videoFormat: MediaFormat? = null
    @Volatile private var recordStartUs = Long.MAX_VALUE
    @Volatile private var closed = false
    @Volatile private var stopping = false
    @Volatile var isRecording = false
        private set

    private val tag = "VideoRecorder"
    @Volatile private var releasing = false

    private companion object {
        /**
         * One camera thread for the whole app, never stopped: a camera that finishes opening after
         * its screen is gone still gets its callback (and is closed), and a new session is always
         * handled after the previous one was released.
         */
        val sharedCameraHandler: Handler by lazy {
            Handler(HandlerThread("camera").apply { start() }.looper)
        }
    }

    /**
     * Clock used by the encoder's timestamps. The camera reports its timestamp source, but some
     * devices (e.g. OnePlus/Qualcomm) convert them before they reach the encoder, so it is
     * detected from the first encoded frame.
     */
    @Volatile private var monotonicClock = !config.realtimeTimestamps

    private fun clockNs(): Long =
        if (monotonicClock) System.nanoTime() else SystemClock.elapsedRealtimeNanos()

    private fun detectClock(ptsUs: Long) {
        val dMono = kotlin.math.abs(ptsUs - System.nanoTime() / 1000)
        val dReal = kotlin.math.abs(ptsUs - SystemClock.elapsedRealtimeNanos() / 1000)
        monotonicClock = dMono <= dReal
        Log.i(tag, "encoder clock: ${if (monotonicClock) "monotonic" else "boottime"}")
    }

    // ---------------------------------------------------------------- open / preview

    @SuppressLint("MissingPermission")
    fun open(preview: Surface, listener: Listener) {
        previewSurface = preview
        cameraHandler.post {
            if (closed) return@post
            try {
                prepareVideoEncoder()
                cameraManager.openCamera(config.cameraId, object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        if (closed) { camera.close(); return }
                        device = camera
                        try {
                            createSession(camera, listener)
                        } catch (e: Exception) { // e.g. the preview surface was just destroyed
                            Log.e(tag, "session failed", e)
                            postError(listener, e.message ?: "session")
                        }
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close()
                        device = null
                        postError(listener, "camera disconnected")
                    }

                    override fun onError(camera: CameraDevice, error: Int) {
                        camera.close()
                        device = null
                        postError(listener, "camera error $error")
                    }
                }, cameraHandler)
            } catch (e: Exception) {
                Log.e(tag, "open failed", e)
                postError(listener, e.message ?: e.javaClass.simpleName)
            }
        }
    }

    private fun prepareVideoEncoder() {
        val w = config.size.width
        val h = config.size.height
        val fps = config.fps
        val format = MediaFormat.createVideoFormat(CaptureConfigChooser.VIDEO_MIME, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, config.videoBitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_OPERATING_RATE, fps)
            setInteger(MediaFormat.KEY_PRIORITY, 0) // realtime
            // A keyframe every 0.2 s: seeking never has to decode more than ~48 frames.
            setFloat(MediaFormat.KEY_I_FRAME_INTERVAL, 0.2f)
            if (config.highSpeed) setInteger(MediaFormat.KEY_CAPTURE_RATE, fps)
        }
        val codec = MediaCodec.createEncoderByType(CaptureConfigChooser.VIDEO_MIME)
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        } catch (e: Exception) {
            // Some encoders reject the operating rate hint at high fps; retry without it.
            Log.w(tag, "encoder configure failed, retrying without operating rate", e)
            codec.reset()
            format.removeKey(MediaFormat.KEY_OPERATING_RATE)
            format.removeKey(MediaFormat.KEY_PRIORITY)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        }
        encoderSurface = codec.createInputSurface()
        videoEncoder = codec
        Log.i(tag, "config=$config encoder=${codec.name} format=$format")
    }

    @Suppress("DEPRECATION")
    private fun createSession(camera: CameraDevice, listener: Listener) {
        val surfaces = listOf(previewSurface!!, encoderSurface!!)
        val callback = object : CameraCaptureSession.StateCallback() {
            override fun onConfigured(s: CameraCaptureSession) {
                if (closed) { s.close(); return }
                session = s
                try {
                    // The encoder must consume frames from the start: in high-speed mode some
                    // camera HALs (e.g. Qualcomm) stall if the recording stream is not drained.
                    val enc = videoEncoder!!
                    enc.start()
                    videoThread = Thread({ drainVideo(enc, listener) }, "video-encoder").apply { start() }
                    setRepeating()
                } catch (e: Exception) {
                    Log.e(tag, "preview failed", e)
                    postError(listener, e.message ?: "preview")
                }
            }

            override fun onConfigureFailed(s: CameraCaptureSession) {
                postError(listener, "session configuration failed")
            }
        }
        if (config.highSpeed) {
            camera.createConstrainedHighSpeedCaptureSession(surfaces, callback, cameraHandler)
        } else {
            camera.createCaptureSession(surfaces, callback, cameraHandler)
        }
    }

    /** Preview and encoder are always both targeted; frames are discarded until recording starts. */
    private fun setRepeating() {
        val camera = device ?: return
        val s = session ?: return
        val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_RECORD).apply {
            addTarget(previewSurface!!)
            addTarget(encoderSurface!!)
            set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(config.fps, config.fps))
        }
        if (s is CameraConstrainedHighSpeedCaptureSession) {
            s.setRepeatingBurst(s.createHighSpeedRequestList(builder.build()), null, cameraHandler)
        } else {
            builder.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
            builder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
            s.setRepeatingRequest(builder.build(), null, cameraHandler)
        }
    }

    // ---------------------------------------------------------------- recording

    /** Starts writing frames to [outputFile]. Call on the main thread after onReady. */
    fun startRecording(listener: Listener) {
        if (isRecording || closed) return
        isRecording = true
        cameraHandler.post {
            try {
                outputFile.parentFile?.mkdirs()
                outputFile.delete()
                val m = SyncMuxer(outputFile, config.sensorOrientation, recordAudio)
                synchronized(trackLock) {
                    videoFormat?.let { m.addTrack(it, video = true) }
                    recordStartUs = clockNs() / 1000
                    muxer = m
                }
                // Ask for a keyframe right away so the file can start immediately.
                videoEncoder?.setParameters(android.os.Bundle().apply {
                    putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0)
                })
                if (recordAudio) {
                    audioStop = false
                    audioThread = Thread({ recordAudio(m) }, "audio-encoder").apply { start() }
                }
            } catch (e: Exception) {
                Log.e(tag, "start failed", e)
                isRecording = false
                postError(listener, e.message ?: "start")
            }
        }
    }

    /**
     * Stops the recording, finalises the file and closes the camera.
     * [onFinished] runs on the main thread with true if the file is playable.
     */
    fun stopRecording(onFinished: (Boolean) -> Unit) {
        if (!isRecording || stopping) { onFinished(false); return }
        stopping = true
        cameraHandler.post {
            var ok = false
            try {
                runCatching { session?.stopRepeating() }
                runCatching { videoEncoder?.signalEndOfInputStream() }
                audioStop = true
                videoThread?.join(3000)
                audioThread?.join(3000)
                ok = muxer?.finish() == true
            } catch (e: Exception) {
                Log.e(tag, "stop failed", e)
            } finally {
                isRecording = false
                releaseCamera()
            }
            mainHandler.post { onFinished(ok) }
        }
    }

    /** When the file's first frame was captured, on the SystemClock.elapsedRealtime clock. */
    fun videoStartedAt(): Long? {
        val us = muxer?.firstFrameUs ?: return null
        if (us < 0) return null
        return us / 1000 + SystemClock.elapsedRealtime() - clockNs() / 1_000_000
    }

    /** Reports ready only once the first frame has gone through camera and encoder. */
    private fun drainVideo(enc: MediaCodec, listener: Listener) {
        var ready = false
        val info = MediaCodec.BufferInfo()
        var clockDetected = false
        var started = false // first keyframe after the start of the recording was written
        try {
            while (!releasing) {
                val idx = enc.dequeueOutputBuffer(info, 10_000)
                when {
                    idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        synchronized(trackLock) {
                            videoFormat = enc.outputFormat
                            muxer?.addTrack(enc.outputFormat, video = true)
                        }
                    }
                    idx >= 0 -> {
                        if (!clockDetected && info.size > 0) {
                            detectClock(info.presentationTimeUs)
                            clockDetected = true
                        }
                        val buf = enc.getOutputBuffer(idx)
                        val m = muxer
                        val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                        val isKey = info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME != 0
                        if (!ready && !isConfig && info.size > 0) {
                            ready = true
                            mainHandler.post { if (!closed) listener.onReady() }
                        }
                        if (buf != null && m != null && !isConfig && info.presentationTimeUs >= recordStartUs) {
                            if (!started && isKey) started = true
                            if (started) m.write(true, buf, info)
                        }
                        enc.releaseOutputBuffer(idx, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                    }
                    closed -> return
                }
            }
        } catch (e: Exception) {
            Log.e(tag, "video drain failed", e)
        }
    }

    @SuppressLint("MissingPermission")
    private fun recordAudio(m: SyncMuxer) {
        val sampleRate = 44_100
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        var record: AudioRecord? = null
        var enc: MediaCodec? = null
        try {
            record = AudioRecord(
                MediaRecorder.AudioSource.CAMCORDER, sampleRate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(minBuf, 16_384) * 2
            )
            val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }
            enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            enc.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            enc.start()
            record.startRecording()

            val info = MediaCodec.BufferInfo()
            var startNs = -1L
            var samples = 0L
            fun ptsUs() = (startNs + samples * 1_000_000_000L / sampleRate) / 1000

            while (!audioStop) {
                val inIdx = enc.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    val buf = enc.getInputBuffer(inIdx)!!
                    buf.clear()
                    val read = record.read(buf, min(buf.capacity(), 4096))
                    if (read > 0) {
                        if (startNs < 0) {
                            // The first chunk was captured just before now.
                            startNs = clockNs() - (read / 2) * 1_000_000_000L / sampleRate
                        }
                        enc.queueInputBuffer(inIdx, 0, read, ptsUs(), 0)
                        samples += read / 2
                    } else {
                        enc.queueInputBuffer(inIdx, 0, 0, 0, 0)
                    }
                }
                drainAudio(enc, m, info, untilEos = false)
            }
            // End of stream
            var eosQueued = false
            while (!eosQueued) {
                val inIdx = enc.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    enc.queueInputBuffer(inIdx, 0, 0, if (startNs < 0) 0 else ptsUs(), MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    eosQueued = true
                }
                drainAudio(enc, m, info, untilEos = false)
            }
            drainAudio(enc, m, info, untilEos = true)
        } catch (e: Exception) {
            Log.e(tag, "audio failed", e)
            m.dropAudio()
        } finally {
            runCatching { record?.stop() }
            runCatching { record?.release() }
            runCatching { enc?.stop() }
            runCatching { enc?.release() }
        }
    }

    private fun drainAudio(enc: MediaCodec, m: SyncMuxer, info: MediaCodec.BufferInfo, untilEos: Boolean) {
        val deadline = SystemClock.uptimeMillis() + 2000
        while (true) {
            val idx = enc.dequeueOutputBuffer(info, if (untilEos) 10_000 else 0)
            when {
                idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> m.addTrack(enc.outputFormat, video = false)
                idx >= 0 -> {
                    val buf = enc.getOutputBuffer(idx)
                    if (buf != null && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        m.write(false, buf, info)
                    }
                    enc.releaseOutputBuffer(idx, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
                !untilEos -> return
                SystemClock.uptimeMillis() > deadline -> return
            }
        }
    }

    // ---------------------------------------------------------------- teardown

    /** Releases the camera without keeping a recording. Safe to call more than once. */
    fun close() {
        if (closed) return
        if (isRecording && !stopping) {
            stopRecording { }
        }
        closed = true
        cameraHandler.post { if (!isRecording) releaseCamera() }
    }

    private fun releaseCamera() {
        runCatching { session?.close() }
        session = null
        runCatching { device?.close() }
        device = null
        releasing = true // let the drain thread leave the encoder before releasing it
        runCatching { videoThread?.join(500) }
        runCatching { videoEncoder?.stop() }
        runCatching { videoEncoder?.release() }
        videoEncoder = null
        runCatching { encoderSurface?.release() }
        encoderSurface = null
    }

    private fun postError(listener: Listener, msg: String) {
        mainHandler.post { if (!closed) listener.onError(msg) }
    }

}
