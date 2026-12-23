package com.beyvideoassist

import android.content.Context

/**
 * The changes to show once, on the first launch after an update. The notes are part of the app,
 * so they also work offline. Add the new version on top at every release.
 */
object WhatsNew {

    data class Release(val version: String, val notes: Int)

    private val releases = listOf(
        Release("1.4.2", R.array.whats_new_1_4_2),
        Release("1.4.1", R.array.whats_new_1_4_1),
        Release("1.4.0", R.array.whats_new_1_4_0),
        Release("1.3.1", R.array.whats_new_1_3_1),
        Release("1.3.0", R.array.whats_new_1_3_0),
        Release("1.2.0", R.array.whats_new_1_2_0),
        Release("1.1.0", R.array.whats_new_1_1_0),
        Release("1.0.0", R.array.whats_new_1_0_0),
        Release("0.10.0", R.array.whats_new_0_10_0),
        Release("0.9.0", R.array.whats_new_0_9_0),
        Release("0.8.0", R.array.whats_new_0_8_0),
        Release("0.7.0", R.array.whats_new_0_7_0),
        Release("0.6.0", R.array.whats_new_0_6_0),
        Release("0.5.0", R.array.whats_new_0_5_0),
        Release("0.4.0", R.array.whats_new_0_4_0),
    )

    private const val PREFS = "whats_new"
    private const val KEY = "seen"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun current(context: Context) =
        context.packageManager.getPackageInfo(context.packageName, 0)

    /** Releases the user has not seen yet; empty on a first install. */
    fun pending(context: Context): List<Release> {
        val info = current(context)
        val version = info.versionName ?: return emptyList()
        val seen = prefs(context).getString(KEY, null)
        val news = releases.filter {
            if (seen != null) {
                UpdateChecker.isNewer(it.version, seen) && !UpdateChecker.isNewer(it.version, version)
            } else {
                // Versions before 0.6.0 did not record anything: tell an update from a new install.
                it.version == version && info.firstInstallTime != info.lastUpdateTime
            }
        }
        if (news.isEmpty()) markSeen(context)
        return news
    }

    fun markSeen(context: Context) {
        prefs(context).edit().putString(KEY, current(context).versionName).apply()
    }
}
