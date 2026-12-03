package org.openscan.qr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream

/** Offline QR generator: text, URL, clipboard and Wi-Fi. Uses zxing's QRCodeWriter only. */
class CreateActivity : AppCompatActivity() {

    private lateinit var pal: Palette
    private var mode = 0       // 0 text, 1 url, 2 clipboard, 3 wifi
    private var security = 0   // 0 WPA, 1 WEP, 2 none
    private var bitmap: Bitmap? = null

    private lateinit var qrView: ImageView
    private lateinit var input: EditText
    private lateinit var ssid: EditText
    private lateinit var pass: EditText
    private lateinit var wifiBox: LinearLayout
    private lateinit var actionRow: LinearLayout
    private val modeChips = ArrayList<TextView>()
    private val secChips = ArrayList<TextView>()

    private val createDoc =
        registerForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
            if (uri != null) writeTo(uri)
        }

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
        val title = label(getString(R.string.create), 20f, Color.WHITE, true)
        title.setPadding(dp(14), 0, 0, 0)
        bar.addView(title)
        root.addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(4), dp(16), dp(24))

        // mode chips
        val chipRow = LinearLayout(this)
        chipRow.orientation = LinearLayout.HORIZONTAL
        val modeLabels = intArrayOf(R.string.kind_text, R.string.kind_url, R.string.mode_clip, R.string.kind_wifi)
        for (i in modeLabels.indices) {
            val c = chip(getString(modeLabels[i])) { setMode(i) }
            modeChips.add(c)
            chipRow.addView(c, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            })
        }
        col.addView(chipRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        input = field(getString(R.string.create_text_hint))
        input.minLines = 4
        input.gravity = Gravity.TOP or Gravity.START
        col.addView(input, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(14) })

        wifiBox = LinearLayout(this)
        wifiBox.orientation = LinearLayout.VERTICAL
        ssid = field(getString(R.string.create_ssid))
        pass = field(getString(R.string.wifi_password))
        wifiBox.addView(ssid, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        wifiBox.addView(pass, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) })
        val secRow = LinearLayout(this)
        secRow.orientation = LinearLayout.HORIZONTAL
        val secLabels = intArrayOf(R.string.sec_wpa, R.string.sec_wep, R.string.sec_none)
        for (i in secLabels.indices) {
            val c = chip(getString(secLabels[i])) { setSecurity(i) }
            secChips.add(c)
            secRow.addView(c, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = dp(6) })
        }
        wifiBox.addView(secRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) })
        wifiBox.visibility = View.GONE
        col.addView(wifiBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(14) })

        qrView = ImageView(this)
        qrView.setBackgroundColor(Color.WHITE)
        qrView.setPadding(dp(10), dp(10), dp(10), dp(10))
        qrView.scaleType = ImageView.ScaleType.FIT_CENTER
        qrView.visibility = View.GONE
        col.addView(qrView, LinearLayout.LayoutParams(dp(260), dp(260)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(20)
        })

        actionRow = LinearLayout(this)
        actionRow.orientation = LinearLayout.HORIZONTAL
        actionRow.visibility = View.GONE
        actionRow.addView(pill(pal, R.drawable.ic_download, R.string.save_png, true) { savePng() },
            LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(6) })
        actionRow.addView(pill(pal, R.drawable.ic_share, R.string.share, false) { shareImage() },
            LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(6) })
        col.addView(actionRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(18) })

        val sv = ScrollView(this)
        sv.addView(col)
        root.addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            root.setPadding(0, b.top, 0, b.bottom)
            insets
        }
        setContentView(root)
        setMode(0)
        setSecurity(0)
    }

    // ---------- UI helpers

    private fun chip(text: String, onClick: () -> Unit): TextView {
        val t = label(text, 13f, Color.WHITE, true)
        t.gravity = Gravity.CENTER
        t.setPadding(dp(6), dp(11), dp(6), dp(11))
        t.setOnClickListener { onClick() }
        return t
    }

    private fun styleChip(c: TextView, on: Boolean) {
        c.background = ripple(roundBg(if (on) pal.accent else pal.surface2, dp(20).toFloat()))
        c.setTextColor(if (on) pal.onAccent else Color.WHITE)
    }

    private fun field(hint: String): EditText {
        val e = EditText(this)
        e.hint = hint
        e.setHintTextColor(pal.muted)
        e.setTextColor(Color.WHITE)
        e.textSize = 16f
        e.background = roundBg(pal.surface, dp(14).toFloat())
        e.setPadding(dp(14), dp(14), dp(14), dp(14))
        e.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                regenerate()
            }
        })
        return e
    }

    private fun setMode(m: Int) {
        mode = m
        for (i in modeChips.indices) styleChip(modeChips[i], i == m)
        input.visibility = if (m == 3) View.GONE else View.VISIBLE
        wifiBox.visibility = if (m == 3) View.VISIBLE else View.GONE
        if (m == 1) {
            input.hint = getString(R.string.create_url_hint)
            input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        } else {
            input.hint = getString(R.string.create_text_hint)
            input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        if (m == 2) {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            val clip = cm.primaryClip
            val text = if (clip != null && clip.itemCount > 0) {
                clip.getItemAt(0).coerceToText(this)?.toString() ?: ""
            } else {
                ""
            }
            if (text.isEmpty()) Toast.makeText(this, R.string.clip_empty, Toast.LENGTH_SHORT).show()
            input.setText(text)
        }
        regenerate()
    }

    private fun setSecurity(s: Int) {
        security = s
        for (i in secChips.indices) styleChip(secChips[i], i == s)
        pass.visibility = if (s == 2) View.GONE else View.VISIBLE
        regenerate()
    }

    // ---------- QR generation

    private fun esc(s: String): String = s.replace("\\", "\\\\").replace(";", "\\;")
        .replace(",", "\\,").replace(":", "\\:").replace("\"", "\\\"")

    private fun payload(): String {
        return when (mode) {
            3 -> {
                val name = ssid.text.toString()
                if (name.isEmpty()) {
                    ""
                } else {
                    val type = when (security) {
                        0 -> "WPA"
                        1 -> "WEP"
                        else -> "nopass"
                    }
                    val pw = pass.text.toString()
                    val pwPart = if (security != 2 && pw.isNotEmpty()) "P:" + esc(pw) + ";" else ""
                    "WIFI:T:" + type + ";S:" + esc(name) + ";" + pwPart + ";"
                }
            }
            1 -> {
                val t = input.text.toString().trim()
                if (t.isNotEmpty() && !t.contains(":")) "https://$t" else t
            }
            else -> input.text.toString()
        }
    }

    private fun regenerate() {
        if (!::qrView.isInitialized || !::input.isInitialized || !::pass.isInitialized) return
        val text = payload()
        if (text.isEmpty()) {
            bitmap = null
            qrView.visibility = View.GONE
            actionRow.visibility = View.GONE
            return
        }
        try {
            val size = 768
            val hints = mapOf(EncodeHintType.MARGIN to 2, EncodeHintType.CHARACTER_SET to "UTF-8")
            val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
            val px = IntArray(size * size)
            for (y in 0 until size) {
                val o = y * size
                for (x in 0 until size) px[o + x] = if (m.get(x, y)) Color.BLACK else Color.WHITE
            }
            val bmp = Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
            bitmap = bmp
            qrView.setImageBitmap(bmp)
            qrView.visibility = View.VISIBLE
            actionRow.visibility = View.VISIBLE
        } catch (e: Exception) {
            bitmap = null
            qrView.visibility = View.GONE
            actionRow.visibility = View.GONE
        }
    }

    // ---------- save / share

    private fun fileName() = "OpenScan-" + System.currentTimeMillis() + ".png"

    private fun savePng() {
        val bmp = bitmap ?: return
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues()
            values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName())
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/OpenScan")
            values.put(MediaStore.Images.Media.IS_PENDING, 1)
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri == null) {
                Toast.makeText(this, R.string.save_failed, Toast.LENGTH_SHORT).show()
                return
            }
            try {
                contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
                Toast.makeText(this, R.string.saved_png, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                contentResolver.delete(uri, null, null)
                Toast.makeText(this, R.string.save_failed, Toast.LENGTH_SHORT).show()
            }
        } else {
            // Android 7-9: no storage permission needed with the system file picker.
            createDoc.launch(fileName())
        }
    }

    private fun writeTo(uri: Uri) {
        val bmp = bitmap ?: return
        try {
            contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Toast.makeText(this, R.string.saved_png, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, R.string.save_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareImage() {
        val bmp = bitmap ?: return
        try {
            val dir = File(cacheDir, "share")
            dir.mkdirs()
            val f = File(dir, "openscan-qr.png")
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", f)
            val i = Intent(Intent.ACTION_SEND)
            i.type = "image/png"
            i.putExtra(Intent.EXTRA_STREAM, uri)
            i.clipData = ClipData.newRawUri("", uri)
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            Actions.start(this, Intent.createChooser(i, null))
        } catch (e: Exception) {
            Toast.makeText(this, R.string.save_failed, Toast.LENGTH_SHORT).show()
        }
    }
}
