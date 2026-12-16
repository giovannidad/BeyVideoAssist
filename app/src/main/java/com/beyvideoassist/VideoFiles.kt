package com.beyvideoassist

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import android.webkit.MimeTypeMap
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The current video lives only in the app's private cache (invisible to the gallery) and is
 * deleted when a new one is recorded or the app is closed. Save copies it to the gallery.
 */
object VideoFiles {

    private fun dir(context: Context) = File(context.cacheDir, "video")

    fun newVideoFile(context: Context): File {
        clear(context)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return File(dir(context).apply { mkdirs() }, "BeyVideo_$stamp.mp4")
    }

    /**
     * Copies a video chosen by the user into the cache, as if it had just been recorded. Returns it
     * with its frame rate, or null if it cannot be read; in that case the current video is untouched.
     */
    suspend fun import(context: Context, uri: Uri): Pair<File, Int>? = withContext(Dispatchers.IO) {
        val temp = File(context.cacheDir, "import.tmp")
        try {
            context.contentResolver.openInputStream(uri)!!.use { input -> temp.outputStream().use { input.copyTo(it) } }
            val fps = frameRate(temp) ?: return@withContext null
            val extension = MimeTypeMap.getSingleton()
                .getExtensionFromMimeType(context.contentResolver.getType(uri)) ?: "mp4"
            val target = newVideoFile(context).let { File(it.parentFile, "${it.nameWithoutExtension}.$extension") }
            if (temp.renameTo(target)) target to fps else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("VideoFiles", "import failed", e)
            null
        } finally {
            temp.delete()
        }
    }

    /** Average frame rate over the first frames, or null if the file has no video track. */
    private fun frameRate(file: File): Int? {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.path)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: return null
            extractor.selectTrack(track)
            var frames = 0
            var first = Long.MAX_VALUE
            var last = Long.MIN_VALUE
            while (frames < 240 && extractor.sampleTime >= 0) {
                first = minOf(first, extractor.sampleTime)
                last = maxOf(last, extractor.sampleTime)
                frames++
                if (!extractor.advance()) break
            }
            if (frames < 2 || last <= first) return 30
            return ((frames - 1) * 1_000_000.0 / (last - first)).roundToInt().coerceIn(1, 960)
        } finally {
            extractor.release()
        }
    }

    private fun mimeType(file: File): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "video/mp4"

    fun clear(context: Context) {
        dir(context).listFiles()?.forEach { it.delete() }
    }

    /** Before Android 10 writing to the gallery needs this permission. */
    val legacyWritePermission: String? =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) Manifest.permission.WRITE_EXTERNAL_STORAGE else null

    suspend fun saveToGallery(context: Context, file: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Video.Media.MIME_TYPE, mimeType(file))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/BeyVideoAssist")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                } else {
                    @Suppress("DEPRECATION")
                    val target = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                        "BeyVideoAssist"
                    ).apply { mkdirs() }
                    @Suppress("DEPRECATION")
                    put(MediaStore.Video.Media.DATA, File(target, file.name).absolutePath)
                }
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching false
            resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                ?: return@runCatching false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            true
        }.getOrDefault(false)
    }

    /** Saves a frame as JPEG to Pictures/BeyVideoAssist. */
    suspend fun savePhoto(context: Context, bitmap: Bitmap, name: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/BeyVideoAssist")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                } else {
                    @Suppress("DEPRECATION")
                    val target = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                        "BeyVideoAssist"
                    ).apply { mkdirs() }
                    @Suppress("DEPRECATION")
                    put(MediaStore.Images.Media.DATA, File(target, name).absolutePath)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching false
            val ok = resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) } == true
            if (!ok) { resolver.delete(uri, null, null); return@runCatching false }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            true
        }.getOrDefault(false)
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType(file)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_chooser)))
    }
}
