package com.owo.sentinel

import android.content.Context
import android.content.pm.ApplicationInfo

/** Shown once after an update (never on a fresh install, where the welcome and tour do the job). */
object WhatsNew {
    /** the release these notes belong to: update both with every release.
     *  STAR's rule: at most 5 items and at most 2 jokes (share line + one more); the rest short and plain. */
    const val FOR = "2.1"
    val ITEMS = listOf(
        "Find your phone by SMS" to "From your trusted number, text OWO RING, OWO LOCK or OWO FOUND.",
        "Thief photo" to "Wrong PIN too many times? Say cheese. 📸",
        "More ways to get it back" to "Location at 10% battery, a live watch page on your computer, and remote erase (off unless you switch it on).",
        "Widgets & backup" to "Guard status on your home screen, and a backup for your next phone.",
        "Send the app itself" to "Know someone who loses their phone a lot? (Everyone does.) The paper plane now sends the whole app. Your invite code rides along, and OWO tells you when a friend joins.")

    private fun p(c: Context) = c.getSharedPreferences("whatsnew", Context.MODE_PRIVATE)
    private fun ver(c: Context) = (c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "").removeSuffix("-test")
    /** fresh install: these notes are old news */
    fun mark(c: Context) { p(c).edit().putString("seen", ver(c)).apply() }
    /** true once per new version, if there are notes for it (test copies always have them) */
    fun due(c: Context): Boolean {
        val v = ver(c)
        if (p(c).getString("seen", null) == v) return false
        mark(c)
        val debug = c.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        return (ITEMS.isNotEmpty() && (v == FOR || debug)).also { if (it) shownNow = true }
    }
    /** What's new was shown in this run: other nudges (tips) wait for another day */
    @Volatile var shownNow = false
}
