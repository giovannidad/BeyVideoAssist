package com.beyvideoassist

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * Makes the copy that is shared: 1080x1920 (1920x1080 if landscape), 30 fps, H.264 + AAC at
 * 10 Mbps, which is what Instagram and the other social networks expect. The original is untouched.
 */
@OptIn(UnstableApi::class)
object SocialExport {

    /** [soundtrack] replaces the video's own audio; null keeps it. */
    suspend fun export(context: Context, source: File, fps: Int, soundtrack: File?, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.Main) {
            val suffix = soundtrack?.let { "_" + it.nameWithoutExtension.substringAfterLast('_') } ?: ""
            val target = File(source.parentFile, "${source.nameWithoutExtension}_social$suffix.mp4")
            if (target.length() > 0) return@withContext target // already made for this video
            val part = File(source.parentFile, "${target.name}.part")
            part.delete()

            val portrait = withContext(Dispatchers.IO) { isPortrait(source) }
            val (w, h) = if (portrait) 1080 to 1920 else 1920 to 1080
            val effects = buildList {
                if (fps > 30) add(FrameDropEffect.createDefaultFrameDropEffect(30f))
                add(Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT))
            }
            val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(source)))
                .setEffects(Effects(emptyList(), effects))
                .setRemoveAudio(soundtrack != null)
                .build()
            val sequences = buildList {
                if (soundtrack == null) {
                    add(EditedMediaItemSequence.withAudioAndVideoFrom(listOf(item)))
                } else {
                    add(EditedMediaItemSequence.withVideoFrom(listOf(item)))
                    val audio = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(soundtrack))).build()
                    add(EditedMediaItemSequence.withAudioFrom(listOf(audio)))
                }
            }
            val composition = Composition.Builder(sequences).build()

            val done = CompletableDeferred<Unit>()
            val transformer = Transformer.Builder(context)
                .setPortraitEncodingEnabled(true) // real 1080x1920, not landscape + rotation flag
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(
                    DefaultEncoderFactory.Builder(context)
                        .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(10_000_000).build())
                        .build()
                )
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        done.complete(Unit)
                    }
                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        done.completeExceptionally(exportException)
                    }
                })
                .build()
            try {
                transformer.start(composition, part.absolutePath)
                val holder = ProgressHolder()
                while (withTimeoutOrNull(200) { done.await() } == null) {
                    if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress)
                }
            } catch (e: Throwable) {
                if (!done.isCompleted) transformer.cancel()
                part.delete()
                throw e
            }
            check(part.renameTo(target)) { "rename failed" }
            target
        }

    private fun isPortrait(file: File): Boolean {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.absolutePath)
            fun value(key: Int) = r.extractMetadata(key)?.toIntOrNull() ?: 0
            val w = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            val h = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            val rotated = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 == 90
            if (rotated) w >= h else h >= w
        } catch (e: Exception) {
            true
        } finally {
            r.release()
        }
    }
}
