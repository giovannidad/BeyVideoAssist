package com.beyvideoassist.assist

import com.beyvideoassist.player.Pcm
import com.beyvideoassist.player.mixInto
import com.beyvideoassist.player.readWav
import com.beyvideoassist.player.writeWav
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class BookmarksAndAudioTest {
    private val n = 96
    private fun still() = IntArray(n * n) { 100 }
    private fun top(cx: Int) = still().also {
        for (y in 42..54) for (x in cx - 6..cx + 6) it[y * n + x] = 230
    }

    private fun LaunchDetector.run(frames: Int, from: Long, moving: Boolean): Long {
        var t = from
        repeat(frames) { add(if (moving) top(if (it % 2 == 0) 30 else 62) else still(), t); t += 33 }
        return t
    }

    @Test fun continuousMovementIsOneBookmark() {
        val d = LaunchDetector(n)
        d.run(120, d.run(10, 0, moving = false), moving = true)
        assertEquals(1, d.events.size)
        assertEquals(d.onsetMs, d.events.single())
    }

    @Test fun movementAfterAPauseIsAnotherBookmark() {
        val d = LaunchDetector(n)
        var t = d.run(10, 0, moving = false)
        t = d.run(10, t, moving = true)
        t = d.run(40, t, moving = false)
        d.run(10, t, moving = true)
        assertEquals(2, d.events.size)
        assertEquals(d.onsetMs, d.events.first())
    }

    @Test fun aShortPauseDoesNotSplitTheMovement() {
        val d = LaunchDetector(n)
        var t = d.run(10, 0, moving = false)
        t = d.run(10, t, moving = true)
        t = d.run(8, t, moving = false)
        d.run(10, t, moving = true)
        assertEquals(1, d.events.size)
    }

    @Test fun infoSurvivesSaving() {
        val info = RecordingInfo(420, listOf(Bookmark(4700, BookmarkKind.ON_TIME), Bookmark(9100, BookmarkKind.MOTION)))
        assertEquals(info, RecordingInfo.decode(info.encode()))
        val withLaunch = info.copy(launch = 4420L..5010L)
        assertEquals(withLaunch, RecordingInfo.decode(withLaunch.encode()))
        assertNull(RecordingInfo.decode("garbage"))
    }

    @Test fun wavRoundTrip() {
        val f = File.createTempFile("bva", ".wav")
        writeWav(f, Pcm(shortArrayOf(1, -2, 300, -32768), 22050))
        val back = readWav(f)
        f.delete()
        assertEquals(22050, back.rate)
        assertArrayEquals(shortArrayOf(1, -2, 300, -32768), back.samples)
    }

    @Test fun soundIsPlacedAtItsTime() {
        val track = ShortArray(10)
        mixInto(track, 1000, Pcm(shortArrayOf(5, 5, 5), 1000), startMs = 4)
        assertArrayEquals(shortArrayOf(0, 0, 0, 0, 5, 5, 5, 0, 0, 0), track)
    }

    @Test fun soundOutsideTheVideoIsCut() {
        val track = ShortArray(4)
        mixInto(track, 1000, Pcm(shortArrayOf(1, 2, 3), 1000), startMs = -2)
        mixInto(track, 1000, Pcm(shortArrayOf(7, 8, 9), 1000), startMs = 3)
        assertArrayEquals(shortArrayOf(3, 0, 0, 7), track)
    }

    @Test fun mixingClipsInsteadOfOverflowing() {
        val track = shortArrayOf(30000, -30000)
        mixInto(track, 1000, Pcm(shortArrayOf(10000, -10000), 1000), startMs = 0)
        assertArrayEquals(shortArrayOf(32767, -32768), track)
    }

    @Test fun sampleRateIsConverted() {
        val track = ShortArray(4)
        mixInto(track, 2000, Pcm(shortArrayOf(0, 100), 1000), startMs = 0)
        assertArrayEquals(shortArrayOf(0, 50, 100, 100), track)
    }
}
