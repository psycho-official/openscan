package org.openscan.qr

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.Gravity
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Colors shared by every screen, derived from the selected theme. */
class Palette(
    val bg: Int,
    val surface: Int,
    val surface2: Int,
    val muted: Int,
    val accent: Int,
    val onAccent: Int
)

object Themes {
    const val DARK = "dark"
    const val AMOLED = "amoled"
    const val YOU = "you"

    private val cyan = 0xFF00E5FF.toInt()

    private fun dark() = Palette(
        0xFF0B0E12.toInt(), 0xFF171A21.toInt(), 0xFF252A33.toInt(),
        0xFF9AA4B2.toInt(), cyan, 0xFF00262B.toInt()
    )

    fun palette(c: Context): Palette = when (Prefs.theme(c)) {
        AMOLED -> Palette(
            0xFF000000.toInt(), 0xFF0D0D0D.toInt(), 0xFF1A1A1A.toInt(),
            0xFF9AA4B2.toInt(), cyan, 0xFF00262B.toInt()
        )
        YOU -> if (Build.VERSION.SDK_INT >= 31) {
            Palette(
                c.getColor(android.R.color.system_neutral1_900),
                c.getColor(android.R.color.system_neutral1_800),
                c.getColor(android.R.color.system_neutral1_700),
                c.getColor(android.R.color.system_neutral2_300),
                c.getColor(android.R.color.system_accent1_200),
                c.getColor(android.R.color.system_accent1_900)
            )
        } else {
            dark()
        }
        else -> dark()
    }
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun roundBg(color: Int, radius: Float): GradientDrawable = GradientDrawable().apply {
    setColor(color)
    cornerRadius = radius
}

fun circleBg(color: Int): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(color)
}

fun ripple(bg: Drawable): RippleDrawable =
    RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), bg, null)

fun Context.circleButton(icon: Int, desc: Int, onClick: () -> Unit): ImageButton {
    val b = ImageButton(this)
    b.setImageResource(icon)
    b.setColorFilter(Color.WHITE)
    b.scaleType = ImageView.ScaleType.CENTER
    b.background = ripple(circleBg(0x66000000))
    b.contentDescription = getString(desc)
    b.setOnClickListener { onClick() }
    return b
}

/** Highlights a toggle button when active. */
fun ImageButton.setActive(pal: Palette, active: Boolean) {
    background = ripple(circleBg(if (active) pal.accent else 0x66000000))
    setColorFilter(if (active) pal.onAccent else Color.WHITE)
}

fun Context.label(text: CharSequence, sizeSp: Float, color: Int, bold: Boolean = false): TextView {
    val t = TextView(this)
    t.text = text
    t.textSize = sizeSp
    t.setTextColor(color)
    if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
    return t
}

/** Full-width rounded button, optional icon (pass 0 for none). */
fun Context.pill(pal: Palette, icon: Int, labelRes: Int, primary: Boolean, onClick: () -> Unit): LinearLayout {
    val fg = if (primary) pal.onAccent else Color.WHITE
    val box = LinearLayout(this)
    box.orientation = LinearLayout.HORIZONTAL
    box.gravity = Gravity.CENTER
    box.background = ripple(roundBg(if (primary) pal.accent else pal.surface2, dp(26).toFloat()))
    box.isClickable = true
    box.isFocusable = true
    if (icon != 0) {
        val iv = ImageView(this)
        iv.setImageResource(icon)
        iv.setColorFilter(fg)
        box.addView(iv, LinearLayout.LayoutParams(dp(20), dp(20)))
    }
    val tv = label(getString(labelRes), 15f, fg, true)
    if (icon != 0) tv.setPadding(dp(10), 0, 0, 0)
    box.addView(tv)
    box.setOnClickListener { onClick() }
    return box
}

/** Square action tile: icon above a short label. */
fun Context.tile(pal: Palette, icon: Int, labelRes: Int, primary: Boolean, onClick: () -> Unit): LinearLayout {
    val fg = if (primary) pal.onAccent else Color.WHITE
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.gravity = Gravity.CENTER
    box.setPadding(dp(8), dp(14), dp(8), dp(12))
    box.background = ripple(roundBg(if (primary) pal.accent else pal.surface2, dp(18).toFloat()))
    box.isClickable = true
    box.isFocusable = true
    val iv = ImageView(this)
    iv.setImageResource(icon)
    iv.setColorFilter(fg)
    box.addView(iv, LinearLayout.LayoutParams(dp(24), dp(24)))
    val tv = label(getString(labelRes), 12f, fg)
    tv.gravity = Gravity.CENTER
    tv.setPadding(0, dp(6), 0, 0)
    box.addView(tv)
    box.setOnClickListener { onClick() }
    return box
}
