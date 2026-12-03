package org.openscan.qr

import android.content.Context

/** Tiny wrapper around SharedPreferences. Everything stays on the device. */
object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    fun welcomeSeen(c: Context) = sp(c).getBoolean("welcome_seen", false)
    fun setWelcomeSeen(c: Context) = sp(c).edit().putBoolean("welcome_seen", true).apply()

    fun theme(c: Context): String = sp(c).getString("theme", Themes.DARK) ?: Themes.DARK
    fun setTheme(c: Context, v: String) = sp(c).edit().putString("theme", v).apply()

    fun incognito(c: Context) = sp(c).getBoolean("incognito", false)
    fun setIncognito(c: Context, v: Boolean) = sp(c).edit().putBoolean("incognito", v).apply()

    fun batch(c: Context) = sp(c).getBoolean("batch", false)
    fun setBatch(c: Context, v: Boolean) = sp(c).edit().putBoolean("batch", v).apply()
}
