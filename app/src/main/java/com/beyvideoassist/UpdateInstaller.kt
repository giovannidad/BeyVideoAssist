package com.beyvideoassist

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Downloads an update APK into the app's private cache and hands it to the system installer. */
object UpdateInstaller {

    private fun dir(context: Context) = File(context.cacheDir, "update")

    /** Removes downloaded updates (called at startup: once installed they are not needed). */
    fun clear(context: Context) {
        dir(context).listFiles()?.forEach { it.delete() }
    }

    /**
     * Downloads [url] reporting progress 0..1 (or -1 if the size is unknown).
     * Returns the file, or null if the download failed or is not an update of this app.
     */
    suspend fun download(context: Context, url: String, version: String, onProgress: (Float) -> Unit): File? =
        withContext(Dispatchers.IO) {
            val target = File(dir(context).apply { mkdirs() }, "BeyVideoAssist-$version.apk")
            val part = File(target.path + ".part")
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 20_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "BeyVideoAssist")
                }
                try {
                    if (conn.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
                    val total = conn.contentLengthLong
                    var done = 0L
                    conn.inputStream.use { input ->
                        part.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                ensureActive() // stops when the user cancels
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                done += n
                                onProgress(if (total > 0) done.toFloat() / total else -1f)
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
                // Make sure it really is BeyVideoAssist before offering to install it.
                val info = context.packageManager.getPackageArchiveInfo(part.path, 0)
                if (info?.packageName != context.packageName) { part.delete(); return@runCatching null }
                part.renameTo(target)
                target
            }.getOrElse { part.delete(); null }
        }

    /** Android 8+: the user must allow this app to install packages (once). */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun allowInstallIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    /** Opens the system installer; the user confirms the update there. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
