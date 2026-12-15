package com.beyvideoassist

import android.content.Context

/** The frame rate and maximum length chosen by the user, remembered between launches. */
object RecordingSettings {

    val DURATIONS = listOf(10, 15, 30, 60, 120, 180)
    private const val DEFAULT_SECONDS = 60

    private fun prefs(context: Context) = context.getSharedPreferences("recording", Context.MODE_PRIVATE)

    /** 0 = never chosen: use the fastest the phone can do. */
    fun fps(context: Context): Int = prefs(context).getInt("fps", 0)
    fun setFps(context: Context, fps: Int) = prefs(context).edit().putInt("fps", fps).apply()

    fun assisted(context: Context): Boolean = prefs(context).getBoolean("assisted", false)
    fun setAssisted(context: Context, on: Boolean) = prefs(context).edit().putBoolean("assisted", on).apply()

    fun maxSeconds(context: Context): Int =
        prefs(context).getInt("seconds", DEFAULT_SECONDS).takeIf { it in DURATIONS } ?: DEFAULT_SECONDS
    fun setMaxSeconds(context: Context, seconds: Int) = prefs(context).edit().putInt("seconds", seconds).apply()
}
