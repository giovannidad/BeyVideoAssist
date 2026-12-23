package com.beyvideoassist

import android.content.Context
import com.beyvideoassist.assist.AreaChoice
import com.beyvideoassist.assist.AudioChoice
import com.beyvideoassist.assist.LaunchArea
import com.beyvideoassist.assist.Sensitivity
import com.beyvideoassist.assist.ToleranceChoice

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

    /** Height of the rectangle watched in assisted mode. */
    fun areaChoice(context: Context): AreaChoice =
        AreaChoice.entries.firstOrNull { it.name == prefs(context).getString("area", null) } ?: AreaChoice.HIGH
    fun setAreaChoice(context: Context, choice: AreaChoice) = prefs(context).edit().putString("area", choice.name).apply()

    fun customArea(context: Context): LaunchArea = prefs(context).let {
        LaunchArea.restore(it.getFloat("area_top", LaunchArea.MEDIUM.top), it.getFloat("area_bottom", LaunchArea.MEDIUM.bottom))
    }
    fun setCustomArea(context: Context, area: LaunchArea) =
        prefs(context).edit().putFloat("area_top", area.top).putFloat("area_bottom", area.bottom).apply()

    fun toleranceChoice(context: Context): ToleranceChoice =
        ToleranceChoice.entries.firstOrNull { it.name == prefs(context).getString("tolerance", null) } ?: ToleranceChoice.MEDIUM
    fun setToleranceChoice(context: Context, choice: ToleranceChoice) = prefs(context).edit().putString("tolerance", choice.name).apply()

    fun customSensitivity(context: Context): Int =
        prefs(context).getInt("sensitivity", Sensitivity.DEFAULT).coerceIn(Sensitivity.MIN, Sensitivity.MAX)
    fun setCustomSensitivity(context: Context, value: Int) = prefs(context).edit().putInt("sensitivity", value).apply()

    fun audioChoice(context: Context): AudioChoice =
        AudioChoice.entries.firstOrNull { it.name == prefs(context).getString("audio", null) } ?: AudioChoice.COUNTDOWN
    fun setAudioChoice(context: Context, choice: AudioChoice) = prefs(context).edit().putString("audio", choice.name).apply()

    /** Whether the paths of the tops are followed and offered after a recording. */
    fun trails(context: Context): Boolean = prefs(context).getBoolean("trails", true)
    fun setTrails(context: Context, on: Boolean) = prefs(context).edit().putBoolean("trails", on).apply()

    fun maxSeconds(context: Context): Int =
        prefs(context).getInt("seconds", DEFAULT_SECONDS).takeIf { it in DURATIONS } ?: DEFAULT_SECONDS
    fun setMaxSeconds(context: Context, seconds: Int) = prefs(context).edit().putInt("seconds", seconds).apply()
}
