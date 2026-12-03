package org.openscan.qr

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity

object Dialogs {
    const val REPO = "https://github.com/y2ki7/openscan"

    /**
     * Welcome / About sheet. On first run it also hosts the language picker and cannot be
     * cancelled; [onClose] receives true only when the user pressed "Get started".
     */
    fun welcome(a: AppCompatActivity, first: Boolean, onClose: (Boolean) -> Unit) {
        val pal = Themes.palette(a)
        val version = try {
            a.packageManager.getPackageInfo(a.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
        var accepted = false
        val dlg = Dialog(a)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        if (first) dlg.setCancelable(false)
        dlg.setOnDismissListener { onClose(accepted) }

        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL
        box.setPadding(a.dp(24), a.dp(28), a.dp(24), a.dp(20))
        box.background = roundBg(pal.surface, a.dp(28).toFloat())

        val logo = ImageView(a)
        logo.setImageResource(R.drawable.ic_launcher_fg)
        logo.background = roundBg(0xFF0B0E12.toInt(), a.dp(20).toFloat())
        box.addView(logo, LinearLayout.LayoutParams(a.dp(84), a.dp(84)))

        val title = a.label(a.getString(R.string.app_name), 22f, Color.WHITE, true)
        box.addView(title, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
            topMargin = a.dp(14)
        })
        box.addView(a.label(version, 13f, pal.muted))

        // language row
        val langRow = LinearLayout(a)
        langRow.orientation = LinearLayout.HORIZONTAL
        langRow.gravity = Gravity.CENTER_VERTICAL
        langRow.setPadding(a.dp(16), a.dp(12), a.dp(16), a.dp(12))
        langRow.background = ripple(roundBg(pal.surface2, a.dp(16).toFloat()))
        langRow.isClickable = true
        langRow.addView(
            a.label(a.getString(R.string.language), 15f, Color.WHITE),
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        )
        langRow.addView(a.label(Lang.name(a), 15f, pal.accent, true))
        langRow.setOnClickListener { Lang.pick(a) { dlg.dismiss() } }
        box.addView(langRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = a.dp(18)
        })

        // privacy highlights
        val feats = LinearLayout(a)
        feats.orientation = LinearLayout.VERTICAL
        feats.setPadding(a.dp(8), a.dp(14), a.dp(8), a.dp(4))
        val items = listOf(
            R.string.feat_offline, R.string.feat_trackers,
            R.string.feat_oss, R.string.feat_history
        )
        for (f in items) {
            val line = LinearLayout(a)
            line.orientation = LinearLayout.HORIZONTAL
            line.gravity = Gravity.CENTER_VERTICAL
            line.setPadding(0, a.dp(5), 0, a.dp(5))
            line.addView(a.label("✓", 16f, pal.accent, true))
            val t = a.label(a.getString(f), 15f, Color.WHITE)
            t.setPadding(a.dp(12), 0, 0, 0)
            line.addView(t)
            feats.addView(line)
        }
        box.addView(feats, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val msg = a.label(a.getString(R.string.support_msg), 14f, pal.muted)
        msg.gravity = Gravity.CENTER
        msg.setLineSpacing(0f, 1.15f)
        box.addView(msg, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = a.dp(10)
        })

        val link = a.label("github.com/y2ki7/openscan", 13f, pal.accent)
        link.setPadding(0, a.dp(10), 0, a.dp(18))
        link.setOnClickListener { Actions.view(a, REPO) }
        box.addView(link)

        box.addView(
            a.pill(pal, R.drawable.ic_github, R.string.github_btn, !first) { Actions.view(a, REPO) },
            LinearLayout.LayoutParams(MATCH_PARENT, a.dp(52))
        )

        if (first) {
            val go = a.pill(pal, 0, R.string.start, true) {
                accepted = true
                dlg.dismiss()
            }
            box.addView(go, LinearLayout.LayoutParams(MATCH_PARENT, a.dp(52)).apply {
                topMargin = a.dp(10)
            })
        } else {
            val closeTv = a.label(a.getString(R.string.close), 14f, pal.muted)
            closeTv.gravity = Gravity.CENTER
            closeTv.setPadding(0, a.dp(16), 0, a.dp(4))
            closeTv.setOnClickListener { dlg.dismiss() }
            box.addView(closeTv, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }

        val sv = ScrollView(a)
        sv.isVerticalScrollBarEnabled = false
        sv.addView(box)
        dlg.setContentView(sv)
        dlg.show()
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout((a.resources.displayMetrics.widthPixels * 0.92).toInt(), WRAP_CONTENT)
        }
    }
}
