package org.openscan.qr

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

class SettingsActivity : AppCompatActivity() {

    private lateinit var pal: Palette

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        pal = Themes.palette(this)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(pal.bg)

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setPadding(dp(16), dp(12), dp(16), dp(12))
        bar.addView(circleButton(R.drawable.ic_back, R.string.back) { finish() },
            LinearLayout.LayoutParams(dp(48), dp(48)))
        val title = label(getString(R.string.settings), 20f, Color.WHITE, true)
        title.setPadding(dp(14), 0, 0, 0)
        bar.addView(title)
        root.addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        list.setPadding(dp(16), dp(8), dp(16), dp(16))
        root.addView(list, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        list.addView(row(R.string.language, Lang.name(this)) { Lang.pick(this) }, rowLp())
        list.addView(row(R.string.theme, themeName(Prefs.theme(this))) { pickTheme() }, rowLp())
        list.addView(row(R.string.about, "") { Dialogs.welcome(this, false) {} }, rowLp())

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            root.setPadding(0, b.top, 0, b.bottom)
            insets
        }
        setContentView(root)
    }

    private fun rowLp() = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
        topMargin = dp(10)
    }

    private fun row(title: Int, value: String, onClick: () -> Unit): LinearLayout {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(dp(18), dp(18), dp(18), dp(18))
        r.background = ripple(roundBg(pal.surface, dp(18).toFloat()))
        r.isClickable = true
        r.addView(label(getString(title), 16f, Color.WHITE), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        if (value.isNotEmpty()) r.addView(label(value, 15f, pal.accent, true))
        r.setOnClickListener { onClick() }
        return r
    }

    private fun themeName(key: String): String = getString(
        when (key) {
            Themes.AMOLED -> R.string.theme_amoled
            Themes.YOU -> R.string.theme_you
            else -> R.string.theme_dark
        }
    )

    private fun pickTheme() {
        val keys = ArrayList<String>()
        keys.add(Themes.DARK)
        keys.add(Themes.AMOLED)
        if (Build.VERSION.SDK_INT >= 31) keys.add(Themes.YOU)
        val names = keys.map { themeName(it) }.toTypedArray()
        val checked = keys.indexOf(Prefs.theme(this)).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(R.string.theme)
            .setSingleChoiceItems(names, checked) { d, which ->
                d.dismiss()
                Prefs.setTheme(this, keys[which])
                recreate()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
