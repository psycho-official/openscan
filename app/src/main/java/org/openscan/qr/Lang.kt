package org.openscan.qr

import android.app.Activity
import android.content.Context
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/** Per-app language selection (AppCompat application locales). */
object Lang {
    val all = listOf(
        "en" to "English",
        "fr" to "Français",
        "es" to "Español",
        "de" to "Deutsch",
        "it" to "Italiano",
        "pt" to "Português",
        "ru" to "Русский",
        "ar" to "العربية",
        "zh" to "中文",
        "ja" to "日本語",
        "hi" to "हिन्दी"
    )

    fun current(c: Context): String {
        val locales = AppCompatDelegate.getApplicationLocales()
        val fromApp = if (!locales.isEmpty) locales[0]?.language else null
        val lang = fromApp ?: c.resources.configuration.locales[0].language
        return if (all.any { it.first == lang }) lang else "en"
    }

    fun name(c: Context): String = all.first { it.first == current(c) }.second

    fun set(tag: String) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    /** Shows the language list; [beforeChange] runs just before the activity is recreated. */
    fun pick(a: Activity, beforeChange: () -> Unit = {}) {
        val names = all.map { it.second }.toTypedArray()
        val checked = all.indexOfFirst { it.first == current(a) }
        AlertDialog.Builder(a)
            .setTitle(R.string.language)
            .setSingleChoiceItems(names, checked) { d, which ->
                d.dismiss()
                beforeChange()
                set(all[which].first)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
