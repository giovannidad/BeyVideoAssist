package com.beyvideoassist.recorder

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.util.Size

/** One capture mode of the rear camera. */
data class CaptureConfig(
    val cameraId: String,
    val size: Size,
    val fps: Int,
    val highSpeed: Boolean,
    val sensorOrientation: Int,
    /** true if sensor timestamps use elapsedRealtimeNanos, false if they use System.nanoTime */
    val realtimeTimestamps: Boolean,
) {
    /** Generous because of the short GOP (fast seeking): ~45 Mbps for 720p@240. */
    val videoBitrate: Int
        get() = (size.width.toLong() * size.height * fps / 5).coerceIn(8_000_000L, 80_000_000L).toInt()
}

object CaptureConfigChooser {

    private const val MAX_PIXELS = 1920 * 1080
    const val VIDEO_MIME = MediaFormat.MIMETYPE_VIDEO_AVC

    /**
     * Every frame rate this device can record at with its rear camera, one mode per rate,
     * fastest first (240, 120, 60, 30). Empty if there is no rear camera.
     */
    fun options(manager: CameraManager): List<CaptureConfig> {
        val found = ArrayList<CaptureConfig>()
        val cameraId = manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.LENS_FACING) == CameraMetadata.LENS_FACING_BACK
        } ?: return found

        val ch = manager.getCameraCharacteristics(cameraId)
        val orientation = ch.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
        val realtime = ch.get(CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE) ==
            CameraMetadata.SENSOR_INFO_TIMESTAMP_SOURCE_REALTIME
        val map = ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: return found
        val caps = ch.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)

        // 1. Constrained high-speed session (120/240 fps) if the camera supports it.
        if (caps.contains(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_CONSTRAINED_HIGH_SPEED_VIDEO)) {
            val hsSizes = runCatching { map.highSpeedVideoSizes.toList() }.getOrDefault(emptyList())
            for (target in intArrayOf(240, 120)) {
                val best = hsSizes
                    .filter { it.width * it.height <= MAX_PIXELS }
                    .filter { s ->
                        runCatching { map.getHighSpeedVideoFpsRangesFor(s) }.getOrNull()
                            ?.any { it.lower == target && it.upper == target } == true
                    }
                    .filter { encoderSupports(it, target) }
                    // 720p is plenty for analysis and keeps the encoder fast; prefer it over 1080p at 240 fps.
                    .sortedWith(compareBy<Size> { if (target == 240 && it.height > 720) 1 else 0 }
                        .thenByDescending { it.width * it.height })
                    .firstOrNull()
                if (best != null) {
                    found += CaptureConfig(cameraId, best, target, true, orientation, realtime)
                }
            }
        }

        // 2. Regular session at 60 or 30 fps.
        val ranges = ch.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES) ?: emptyArray()
        val sizes = map.getOutputSizes(MediaCodec::class.java)?.toList().orEmpty()
            .filter { it.width * it.height <= MAX_PIXELS }
            .filter { it.width * 9 == it.height * 16 } // 16:9
            .sortedByDescending { it.width * it.height }
        for (target in intArrayOf(60, 30)) {
            if (ranges.none { it.upper >= target }) continue
            val size = sizes.firstOrNull { s ->
                val minFrameNs = map.getOutputMinFrameDuration(MediaCodec::class.java, s)
                (minFrameNs == 0L || minFrameNs <= 1_000_000_000L / target) && encoderSupports(s, target)
            } ?: continue
            found += CaptureConfig(cameraId, size, target, false, orientation, realtime)
        }
        if (found.isEmpty()) {
            val fallback = sizes.firstOrNull() ?: Size(1280, 720)
            found += CaptureConfig(cameraId, fallback, 30, false, orientation, realtime)
        }
        return found
    }

    private fun encoderSupports(size: Size, fps: Int): Boolean {
        val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        return codecs.any { info ->
            info.isEncoder && info.supportedTypes.any { it.equals(VIDEO_MIME, true) } &&
                runCatching {
                    val vc: MediaCodecInfo.VideoCapabilities = checkNotNull(
                        info.getCapabilitiesForType(VIDEO_MIME).videoCapabilities)
                    // Encoders often under-report high frame rates; accept if the size is supported
                    // and the reported rate is at least half of what we need.
                    vc.isSizeSupported(size.width, size.height) &&
                        (vc.areSizeAndRateSupported(size.width, size.height, fps.toDouble()) ||
                            vc.getSupportedFrameRatesFor(size.width, size.height).upper >= fps / 2.0)
                }.getOrDefault(false)
        }
    }
}
