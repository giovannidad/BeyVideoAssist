package com.beyvideoassist

import android.app.ActivityManager
import android.content.Context
import android.os.StatFs

private const val MB = 1024L * 1024L

/** How much is missing before a recording can safely start (0 = enough). */
data class Shortage(val storageBytes: Long, val ramBytes: Long)

object ResourceCheck {

    /** Camera, encoder and player buffers need about this much free RAM. */
    private const val MIN_FREE_RAM = 350 * MB
    /** Left free on top of the video, so the system keeps working. */
    private const val STORAGE_MARGIN = 200 * MB
    private const val AUDIO_BITRATE = 128_000

    /** Space taken by the longest possible recording, plus a margin. */
    fun neededStorage(videoBitrate: Int, seconds: Long): Long =
        (videoBitrate.toLong() + AUDIO_BITRATE) / 8 * seconds + STORAGE_MARGIN

    fun evaluate(freeStorage: Long, neededStorage: Long, freeRam: Long, lowMemory: Boolean, lowThreshold: Long): Shortage? {
        val neededRam = if (lowMemory) maxOf(MIN_FREE_RAM, lowThreshold + 100 * MB) else MIN_FREE_RAM
        val storage = (neededStorage - freeStorage).coerceAtLeast(0)
        val ram = (neededRam - freeRam).coerceAtLeast(0)
        return if (storage == 0L && ram == 0L) null else Shortage(storage, ram)
    }

    /** null if everything is fine. */
    fun check(context: Context, videoBitrate: Int, seconds: Long): Shortage? {
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        return evaluate(
            freeStorage = StatFs(context.cacheDir.path).availableBytes,
            neededStorage = neededStorage(videoBitrate, seconds),
            freeRam = memory.availMem,
            lowMemory = memory.lowMemory,
            lowThreshold = memory.threshold,
        )
    }

    /** Rough amount for the user, rounded up: "150 MB", "1.2 GB". */
    fun roughly(bytes: Long): String {
        val mb = ((bytes + 50 * MB - 1) / (50 * MB)) * 50
        return if (mb < 1000) "$mb MB" else "%.1f GB".format((mb + 99) / 100 / 10.0)
    }
}
