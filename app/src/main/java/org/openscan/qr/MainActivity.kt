package org.openscan.qr

import android.Manifest
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private companion object {
        const val REPO = "https://github.com/y2ki7/openscan-qr"
    }

    private val accent = 0xFF3DDC97.toInt()
    private val dark = 0xFF0B0E12.toInt()
    private val surface = 0xFF171A21.toInt()
    private val surface2 = 0xFF252A33.toInt()
    private val muted = 0xFF9AA4B2.toInt()

    private lateinit var previewView: PreviewView
    private lateinit var overlay: ScanOverlayView
    private lateinit var topBar: LinearLayout
    private lateinit var btnTorch: ImageButton
    private lateinit var card: LinearLayout
    private lateinit var chip: TextView
    private lateinit var content: TextView
    private lateinit var btnOpen: View
    private lateinit var permView: LinearLayout

    private var camera: Camera? = null
    private var cameraStarted = false
    private var askedOnce = false
    private var welcomeShowing = false
    private var torchOn = false
    private var current: QrResult? = null
    @Volatile private var paused = false

    private val exec = Executors.newSingleThreadExecutor()
    private val reader = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.TRY_HARDER to true))
    }

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            if (ok) {
                setPermissionUi(false)
                startCamera()
            } else {
                setPermissionUi(true)
            }
        }

    private val pickImage =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) decodeUri(uri)
        }

    // ---------- cycle de vie

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (paused && card.visibility == View.VISIBLE) {
                    resumeScan()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    override fun onResume() {
        super.onResume()
        if (!welcomeSeen()) {
            if (!welcomeShowing) {
                welcomeShowing = true
                showAbout(true)
            }
        } else {
            checkCamera()
        }
    }

    private fun welcomeSeen() =
        getSharedPreferences("prefs", MODE_PRIVATE).getBoolean("welcome_seen", false)

    private fun checkCamera() {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            setPermissionUi(false)
            if (!cameraStarted) startCamera()
        } else if (!askedOnce) {
            askedOnce = true
            permLauncher.launch(Manifest.permission.CAMERA)
        } else {
            setPermissionUi(true)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        exec.shutdown()
    }

    // ---------- UI

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun roundBg(color: Int, radius: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
    }

    private fun ripple(bg: Drawable) = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), bg, null)

    private fun circleBg(color: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    private fun circleButton(icon: Int, desc: Int, onClick: () -> Unit) = ImageButton(this).apply {
        setImageResource(icon)
        setColorFilter(Color.WHITE)
        scaleType = ImageView.ScaleType.CENTER
        background = ripple(circleBg(0x66000000))
        contentDescription = getString(desc)
        setOnClickListener { onClick() }
    }

    private fun btnLp(startMargin: Int) = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
        marginStart = dp(startMargin)
    }

    private fun action(icon: Int, label: Int, primary: Boolean, onClick: () -> Unit): LinearLayout {
        val fg = if (primary) dark else Color.WHITE
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER
        box.setPadding(dp(8), dp(14), dp(8), dp(12))
        box.background = ripple(roundBg(if (primary) accent else surface2, dp(18).toFloat()))
        box.isClickable = true
        box.isFocusable = true
        val iv = ImageView(this)
        iv.setImageResource(icon)
        iv.setColorFilter(fg)
        box.addView(iv, LinearLayout.LayoutParams(dp(24), dp(24)))
        val tv = TextView(this)
        tv.setText(label)
        tv.setTextColor(fg)
        tv.textSize = 12f
        tv.gravity = Gravity.CENTER
        tv.setPadding(0, dp(6), 0, 0)
        box.addView(tv)
        box.setOnClickListener { onClick() }
        return box
    }

    private fun pill(icon: Int, label: Int, primary: Boolean, onClick: () -> Unit): LinearLayout {
        val fg = if (primary) dark else Color.WHITE
        val box = LinearLayout(this)
        box.orientation = LinearLayout.HORIZONTAL
        box.gravity = Gravity.CENTER
        box.background = ripple(roundBg(if (primary) accent else surface2, dp(26).toFloat()))
        box.isClickable = true
        box.isFocusable = true
        if (icon != 0) {
            val iv = ImageView(this)
            iv.setImageResource(icon)
            iv.setColorFilter(fg)
            box.addView(iv, LinearLayout.LayoutParams(dp(20), dp(20)))
        }
        val tv = TextView(this)
        tv.setText(label)
        tv.setTextColor(fg)
        tv.textSize = 15f
        tv.setTypeface(tv.typeface, android.graphics.Typeface.BOLD)
        if (icon != 0) tv.setPadding(dp(10), 0, 0, 0)
        box.addView(tv)
        box.setOnClickListener { onClick() }
        return box
    }

    private fun buildUi() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val root = FrameLayout(this)
        root.setBackgroundColor(Color.BLACK)

        previewView = PreviewView(this)
        overlay = ScanOverlayView(this)
        overlay.hint = getString(R.string.hint)
        root.addView(previewView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        root.addView(overlay, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        // barre du haut : galerie + GitHub à gauche, lampe à droite
        topBar = LinearLayout(this)
        topBar.orientation = LinearLayout.HORIZONTAL
        topBar.gravity = Gravity.CENTER_VERTICAL
        topBar.setPadding(dp(16), dp(12), dp(16), dp(12))
        val gallery = circleButton(R.drawable.ic_image, R.string.gallery) {
            pickImage.launch("image/*")
        }
        val github = circleButton(R.drawable.ic_github, R.string.about) { showAbout(false) }
        btnTorch = circleButton(R.drawable.ic_flash, R.string.torch) { toggleTorch() }
        topBar.addView(gallery, btnLp(0))
        topBar.addView(github, btnLp(10))
        topBar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        topBar.addView(btnTorch, btnLp(0))
        root.addView(topBar, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.TOP))

        // fiche résultat
        val r = dp(28).toFloat()
        card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.background = GradientDrawable().apply {
            setColor(surface)
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
        }
        card.elevation = dp(12).toFloat()
        card.visibility = View.GONE

        val handle = View(this)
        handle.background = roundBg(surface2, dp(2).toFloat())
        card.addView(handle, LinearLayout.LayoutParams(dp(36), dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(12)
        })

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        chip = TextView(this)
        chip.setTextColor(accent)
        chip.textSize = 12f
        chip.setTypeface(chip.typeface, android.graphics.Typeface.BOLD)
        chip.letterSpacing = 0.06f
        chip.setPadding(dp(12), dp(5), dp(12), dp(5))
        chip.background = roundBg(0x223DDC97, dp(50).toFloat())
        header.addView(chip)
        header.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val close = ImageButton(this)
        close.setImageResource(R.drawable.ic_close)
        close.setColorFilter(muted)
        close.scaleType = ImageView.ScaleType.CENTER
        close.background = ripple(circleBg(0x00000000))
        close.contentDescription = getString(R.string.close)
        close.setOnClickListener { resumeScan() }
        header.addView(close, LinearLayout.LayoutParams(dp(40), dp(40)))
        card.addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        content = TextView(this)
        content.setTextColor(Color.WHITE)
        content.textSize = 17f
        content.maxLines = 8
        content.setLineSpacing(0f, 1.1f)
        content.setTextIsSelectable(true)
        card.addView(content, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = dp(12)
            bottomMargin = dp(18)
        })

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        btnOpen = action(R.drawable.ic_open, R.string.open, true) { openCurrent() }
        val btnCopy = action(R.drawable.ic_copy, R.string.copy, false) { copyCurrent() }
        val btnShare = action(R.drawable.ic_share, R.string.share, false) { shareCurrent() }
        for (b in listOf(btnOpen, btnCopy, btnShare)) {
            row.addView(b, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                marginStart = dp(4)
                marginEnd = dp(4)
            })
        }
        card.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(card, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))

        // écran permission caméra refusée
        permView = LinearLayout(this)
        permView.orientation = LinearLayout.VERTICAL
        permView.gravity = Gravity.CENTER
        permView.setPadding(dp(40), 0, dp(40), 0)
        permView.visibility = View.GONE
        val msg = TextView(this)
        msg.setText(R.string.perm_msg)
        msg.setTextColor(Color.WHITE)
        msg.textSize = 16f
        msg.gravity = Gravity.CENTER
        permView.addView(msg, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            bottomMargin = dp(20)
        })
        val allow = Button(this)
        allow.setText(R.string.perm_btn)
        allow.setTextColor(dark)
        allow.background = ripple(roundBg(accent, dp(26).toFloat()))
        allow.setOnClickListener {
            if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
                permLauncher.launch(Manifest.permission.CAMERA)
            } else {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", packageName, null)
                    )
                )
            }
        }
        permView.addView(allow, LinearLayout.LayoutParams(dp(200), dp(52)))
        root.addView(permView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topBar.setPadding(dp(16), dp(12) + bars.top, dp(16), dp(12))
            card.setPadding(dp(20), dp(12), dp(20), dp(20) + bars.bottom)
            insets
        }
        setContentView(root)
    }

    private fun setPermissionUi(show: Boolean) {
        permView.visibility = if (show) View.VISIBLE else View.GONE
        overlay.visibility = if (show) View.GONE else View.VISIBLE
    }

    private fun showAbout(first: Boolean) {
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
        val dlg = Dialog(this)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        if (first) dlg.setCancelable(false)
        dlg.setOnDismissListener {
            if (first) {
                welcomeShowing = false
                getSharedPreferences("prefs", MODE_PRIVATE).edit()
                    .putBoolean("welcome_seen", true).apply()
                checkCamera()
            }
        }

        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL
        box.setPadding(dp(24), dp(28), dp(24), dp(20))
        box.background = roundBg(surface, dp(28).toFloat())

        val logo = ImageView(this)
        logo.setImageResource(R.drawable.ic_launcher_fg)
        logo.background = roundBg(0xFF101418.toInt(), dp(20).toFloat())
        box.addView(logo, LinearLayout.LayoutParams(dp(84), dp(84)))

        val title = TextView(this)
        title.setText(R.string.app_name)
        title.setTextColor(Color.WHITE)
        title.textSize = 22f
        title.setTypeface(title.typeface, android.graphics.Typeface.BOLD)
        box.addView(title, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
            topMargin = dp(14)
        })

        val ver = TextView(this)
        ver.text = version
        ver.setTextColor(muted)
        ver.textSize = 13f
        box.addView(ver)

        val feats = LinearLayout(this)
        feats.orientation = LinearLayout.VERTICAL
        feats.setPadding(dp(12), dp(18), dp(12), dp(8))
        val items = listOf(
            R.string.feat_offline, R.string.feat_trackers,
            R.string.feat_oss, R.string.feat_perm
        )
        for (f in items) {
            val line = LinearLayout(this)
            line.orientation = LinearLayout.HORIZONTAL
            line.gravity = Gravity.CENTER_VERTICAL
            line.setPadding(0, dp(5), 0, dp(5))
            val check = TextView(this)
            check.text = "✓"
            check.setTextColor(accent)
            check.textSize = 16f
            check.setTypeface(check.typeface, android.graphics.Typeface.BOLD)
            val t = TextView(this)
            t.setText(f)
            t.setTextColor(Color.WHITE)
            t.textSize = 15f
            t.setPadding(dp(12), 0, 0, 0)
            line.addView(check)
            line.addView(t)
            feats.addView(line)
        }
        box.addView(feats, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val msg = TextView(this)
        msg.setText(R.string.support_msg)
        msg.setTextColor(muted)
        msg.textSize = 14f
        msg.gravity = Gravity.CENTER
        msg.setLineSpacing(0f, 1.15f)
        box.addView(msg, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = dp(10)
        })

        val link = TextView(this)
        link.text = "github.com/y2ki7/openscan-qr"
        link.setTextColor(accent)
        link.textSize = 13f
        link.setPadding(0, dp(10), 0, dp(18))
        link.setOnClickListener { openUrl(REPO) }
        box.addView(link)

        val gh = pill(R.drawable.ic_github, R.string.github_btn, !first) { openUrl(REPO) }
        box.addView(gh, LinearLayout.LayoutParams(MATCH_PARENT, dp(52)))

        if (first) {
            val go = pill(0, R.string.start, true) { dlg.dismiss() }
            box.addView(go, LinearLayout.LayoutParams(MATCH_PARENT, dp(52)).apply {
                topMargin = dp(10)
            })
        } else {
            val closeTv = TextView(this)
            closeTv.setText(R.string.close)
            closeTv.setTextColor(muted)
            closeTv.textSize = 14f
            closeTv.gravity = Gravity.CENTER
            closeTv.setPadding(0, dp(16), 0, dp(4))
            closeTv.setOnClickListener { dlg.dismiss() }
            box.addView(closeTv, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }

        dlg.setContentView(box)
        dlg.show()
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout((resources.displayMetrics.widthPixels * 0.9).toInt(), WRAP_CONTENT)
        }
    }

    // ---------- caméra / scan

    private fun startCamera() {
        cameraStarted = true
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build()
                .also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(exec) { analyze(it) }
            provider.unbindAll()
            val cam = provider.bindToLifecycle(
                this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis
            )
            camera = cam
            btnTorch.visibility =
                if (cam.cameraInfo.hasFlashUnit()) View.VISIBLE else View.INVISIBLE
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyze(img: ImageProxy) {
        if (paused) {
            img.close()
            return
        }
        try {
            val plane = img.planes[0]
            val buf = plane.buffer
            val data = ByteArray(buf.remaining())
            buf.get(data)
            val src = PlanarYUVLuminanceSource(
                data, plane.rowStride, img.height, 0, 0, img.width, img.height, false
            )
            val text = reader.decodeWithState(BinaryBitmap(HybridBinarizer(src))).text
            runOnUiThread { if (!paused) showResult(text) }
        } catch (e: Exception) {
            // aucun code dans cette image
        } finally {
            reader.reset()
            img.close()
        }
    }

    private fun decodeUri(uri: Uri) {
        exec.execute {
            val text = decodeImage(uri)
            runOnUiThread {
                if (text != null) showResult(text)
                else Toast.makeText(this, R.string.no_code, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun decodeImage(uri: Uri): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null
            val px = IntArray(bmp.width * bmp.height)
            bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
            val src = RGBLuminanceSource(bmp.width, bmp.height, px)
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(src))).text
        } catch (e: Exception) {
            null
        } finally {
            reader.reset()
        }
    }

    private fun showResult(raw: String) {
        paused = true
        val p = QrParser.parse(this, raw)
        current = p
        chip.setText(p.kind.label)
        content.text = p.display
        btnOpen.visibility = if (p.openUri != null) View.VISIBLE else View.GONE
        overlay.found = true
        card.visibility = View.VISIBLE
        card.translationY = dp(300).toFloat()
        card.animate().translationY(0f).setDuration(260)
            .setInterpolator(DecelerateInterpolator()).start()
        previewView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    private fun resumeScan() {
        card.animate().translationY(card.height.toFloat()).setDuration(200)
            .withEndAction {
                card.visibility = View.GONE
                current = null
                overlay.found = false
                paused = false
            }.start()
    }

    // ---------- actions

    private fun copyCurrent() {
        val p = current ?: return
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
            .setPrimaryClip(ClipData.newPlainText("qr", p.copyValue))
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    private fun shareCurrent() {
        val p = current ?: return
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, p.raw)
        }
        startActivity(Intent.createChooser(i, null))
    }

    private fun openCurrent() {
        val p = current ?: return
        val uri = p.openUri ?: return
        val action = when (p.kind) {
            QrKind.PHONE -> Intent.ACTION_DIAL
            QrKind.EMAIL, QrKind.SMS -> Intent.ACTION_SENDTO
            else -> Intent.ACTION_VIEW
        }
        try {
            startActivity(Intent(action, Uri.parse(uri)))
        } catch (e: Exception) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleTorch() {
        torchOn = !torchOn
        camera?.cameraControl?.enableTorch(torchOn)
        btnTorch.background = ripple(circleBg(if (torchOn) accent else 0x66000000))
        btnTorch.setColorFilter(if (torchOn) dark else Color.WHITE)
    }
}
