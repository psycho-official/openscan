package org.openscan.qr

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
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
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    companion object {
        const val ACTION_SCAN = "org.openscan.qr.action.SCAN"
        const val ACTION_GALLERY = "org.openscan.qr.action.GALLERY"
    }

    private class Spec(val icon: Int, val label: Int, val primary: Boolean, val run: () -> Unit)

    private lateinit var pal: Palette
    private var builtTheme = ""

    private lateinit var previewView: PreviewView
    private lateinit var overlay: ScanOverlayView
    private lateinit var topBar: LinearLayout
    private lateinit var bottomBar: LinearLayout
    private lateinit var btnTorch: ImageButton
    private lateinit var btnBatch: ImageButton
    private lateinit var btnIncognito: ImageButton
    private lateinit var batchLabel: TextView
    private lateinit var card: LinearLayout
    private lateinit var chip: TextView
    private lateinit var warnView: TextView
    private lateinit var content: TextView
    private lateinit var noteView: TextView
    private lateinit var actions: LinearLayout
    private lateinit var permView: LinearLayout

    private var camera: Camera? = null
    private var cameraStarted = false
    private var askedOnce = false
    private var welcomeShowing = false
    private var torchOn = false
    private var current: QrResult? = null
    private var otpRevealed = false
    private var batch = false
    private var incognito = false
    private var batchCount = 0
    private var lastBatchText: String? = null
    private var lastBatchTime = 0L
    private var pendingGallery = false
    @Volatile private var paused = false

    private val exec = Executors.newSingleThreadExecutor()
    private val dbExec = Executors.newSingleThreadExecutor()

    // QR plus the common 1D retail/logistics formats.
    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.TRY_HARDER to true,
                DecodeHintType.POSSIBLE_FORMATS to listOf(
                    BarcodeFormat.QR_CODE, BarcodeFormat.EAN_13, BarcodeFormat.EAN_8,
                    BarcodeFormat.UPC_A, BarcodeFormat.UPC_E,
                    BarcodeFormat.CODE_128, BarcodeFormat.CODE_39
                )
            )
        )
    }

    private val hideLabel = Runnable { batchLabel.visibility = View.GONE }

    private val scaleDetector by lazy {
        ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val cam = camera ?: return true
                val zs = cam.cameraInfo.zoomState.value ?: return true
                val ratio = (zs.zoomRatio * detector.scaleFactor)
                    .coerceIn(zs.minZoomRatio, zs.maxZoomRatio)
                cam.cameraControl.setZoomRatio(ratio)
                return true
            }
        })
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

    // ---------- lifecycle

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pal = Themes.palette(this)
        builtTheme = Prefs.theme(this)
        batch = Prefs.batch(this)
        incognito = Prefs.incognito(this)
        buildUi()
        pendingGallery = intent?.action == ACTION_GALLERY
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_GALLERY) {
            pendingGallery = true
            handlePending()
        }
    }

    override fun onResume() {
        super.onResume()
        if (builtTheme != Prefs.theme(this)) {
            recreate()
            return
        }
        if (!Prefs.welcomeSeen(this)) {
            if (!welcomeShowing) {
                welcomeShowing = true
                Dialogs.welcome(this, true) { accepted ->
                    welcomeShowing = false
                    if (accepted) {
                        Prefs.setWelcomeSeen(this)
                        checkCamera()
                        handlePending()
                    }
                }
            }
        } else {
            checkCamera()
            handlePending()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        batchLabel.removeCallbacks(hideLabel)
        exec.shutdown()
        dbExec.shutdown()
    }

    private fun handlePending() {
        if (pendingGallery && Prefs.welcomeSeen(this)) {
            pendingGallery = false
            pickImage.launch("image/*")
        }
    }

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

    // ---------- UI

    private fun buildUi() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val root = FrameLayout(this)
        root.setBackgroundColor(Color.BLACK)

        previewView = PreviewView(this)
        previewView.setOnTouchListener { _, e ->
            scaleDetector.onTouchEvent(e)
            true
        }
        overlay = ScanOverlayView(this)
        overlay.accent = pal.accent
        overlay.hint = getString(R.string.hint)
        root.addView(previewView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        root.addView(overlay, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        // top bar: settings, history, create on the left; torch on the right
        topBar = LinearLayout(this)
        topBar.orientation = LinearLayout.HORIZONTAL
        topBar.gravity = Gravity.CENTER_VERTICAL
        topBar.setPadding(dp(16), dp(12), dp(16), dp(12))
        val btnSettings = circleButton(R.drawable.ic_settings, R.string.settings) {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        val btnHistory = circleButton(R.drawable.ic_history, R.string.history) {
            startActivity(Intent(this, HistoryActivity::class.java))
        }
        val btnCreate = circleButton(R.drawable.ic_add, R.string.create) {
            startActivity(Intent(this, CreateActivity::class.java))
        }
        btnTorch = circleButton(R.drawable.ic_flash, R.string.torch) { toggleTorch() }
        topBar.addView(btnSettings, topLp(0))
        topBar.addView(btnHistory, topLp(10))
        topBar.addView(btnCreate, topLp(10))
        topBar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        topBar.addView(btnTorch, topLp(0))
        root.addView(topBar, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.TOP))

        // bottom bar: gallery, batch scan, incognito
        bottomBar = LinearLayout(this)
        bottomBar.orientation = LinearLayout.HORIZONTAL
        bottomBar.gravity = Gravity.CENTER
        val btnGallery = circleButton(R.drawable.ic_image, R.string.gallery) { pickImage.launch("image/*") }
        btnBatch = circleButton(R.drawable.ic_layers, R.string.batch_on) { toggleBatch() }
        btnIncognito = circleButton(R.drawable.ic_eye_off, R.string.incognito_on) { toggleIncognito() }
        for (b in listOf(btnGallery, btnBatch, btnIncognito)) {
            bottomBar.addView(b, LinearLayout.LayoutParams(dp(56), dp(56)).apply {
                marginStart = dp(12)
                marginEnd = dp(12)
            })
        }
        root.addView(bottomBar, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
        styleToggles()

        // batch counter pill
        batchLabel = label("", 14f, pal.onAccent, true)
        batchLabel.setPadding(dp(16), dp(8), dp(16), dp(8))
        batchLabel.background = roundBg(pal.accent, dp(20).toFloat())
        batchLabel.visibility = View.GONE
        root.addView(batchLabel, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL))

        // result sheet
        val r = dp(28).toFloat()
        card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.background = android.graphics.drawable.GradientDrawable().apply {
            setColor(pal.surface)
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
        }
        card.elevation = dp(12).toFloat()
        card.visibility = View.GONE

        val handle = View(this)
        handle.background = roundBg(pal.surface2, dp(2).toFloat())
        card.addView(handle, LinearLayout.LayoutParams(dp(36), dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(12)
        })

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        chip = label("", 12f, pal.accent, true)
        chip.letterSpacing = 0.06f
        chip.setPadding(dp(12), dp(5), dp(12), dp(5))
        chip.background = roundBg((pal.accent and 0x00FFFFFF) or 0x22000000, dp(50).toFloat())
        header.addView(chip)
        header.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val close = ImageButton(this)
        close.setImageResource(R.drawable.ic_close)
        close.setColorFilter(pal.muted)
        close.scaleType = ImageView.ScaleType.CENTER
        close.background = ripple(circleBg(0x00000000))
        close.contentDescription = getString(R.string.close)
        close.setOnClickListener { resumeScan() }
        header.addView(close, LinearLayout.LayoutParams(dp(40), dp(40)))
        card.addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        warnView = label("", 13f, 0xFFFFB74D.toInt(), true)
        warnView.setLineSpacing(0f, 1.1f)
        warnView.visibility = View.GONE
        card.addView(warnView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = dp(10)
        })

        content = label("", 17f, Color.WHITE)
        content.maxLines = 8
        content.setLineSpacing(0f, 1.1f)
        content.setTextIsSelectable(true)
        card.addView(content, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = dp(12)
        })

        noteView = label(getString(R.string.tracking_removed), 12f, pal.muted)
        noteView.visibility = View.GONE
        card.addView(noteView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = dp(8)
        })

        actions = LinearLayout(this)
        actions.orientation = LinearLayout.VERTICAL
        card.addView(actions, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = dp(18)
        })
        root.addView(card, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))

        // camera permission denied screen
        permView = LinearLayout(this)
        permView.orientation = LinearLayout.VERTICAL
        permView.gravity = Gravity.CENTER
        permView.setPadding(dp(40), 0, dp(40), 0)
        permView.visibility = View.GONE
        val msg = label(getString(R.string.perm_msg), 16f, Color.WHITE)
        msg.gravity = Gravity.CENTER
        permView.addView(msg, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            bottomMargin = dp(20)
        })
        val allow = Button(this)
        allow.setText(R.string.perm_btn)
        allow.setTextColor(pal.onAccent)
        allow.background = ripple(roundBg(pal.accent, dp(26).toFloat()))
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
            bottomBar.setPadding(0, 0, 0, dp(28) + bars.bottom)
            card.setPadding(dp(20), dp(12), dp(20), dp(20) + bars.bottom)
            (batchLabel.layoutParams as FrameLayout.LayoutParams).topMargin = dp(84) + bars.top
            batchLabel.requestLayout()
            insets
        }
        setContentView(root)
    }

    private fun topLp(startMargin: Int) = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
        marginStart = dp(startMargin)
    }

    private fun setPermissionUi(show: Boolean) {
        permView.visibility = if (show) View.VISIBLE else View.GONE
        overlay.visibility = if (show) View.GONE else View.VISIBLE
    }

    private fun styleToggles() {
        btnBatch.setActive(pal, batch)
        btnIncognito.setActive(pal, incognito)
    }

    private fun toggleBatch() {
        batch = !batch
        Prefs.setBatch(this, batch)
        batchCount = 0
        lastBatchText = null
        styleToggles()
        if (!batch) batchLabel.visibility = View.GONE
        Toast.makeText(this, if (batch) R.string.batch_on else R.string.batch_off, Toast.LENGTH_SHORT).show()
    }

    private fun toggleIncognito() {
        incognito = !incognito
        Prefs.setIncognito(this, incognito)
        styleToggles()
        Toast.makeText(this, if (incognito) R.string.incognito_on else R.string.incognito_off,
            Toast.LENGTH_SHORT).show()
    }

    private fun toggleTorch() {
        torchOn = !torchOn
        camera?.cameraControl?.enableTorch(torchOn)
        btnTorch.setActive(pal, torchOn)
    }

    // ---------- camera and decoding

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
            btnTorch.visibility = if (cam.cameraInfo.hasFlashUnit()) View.VISIBLE else View.INVISIBLE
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
            val res = reader.decodeWithState(BinaryBitmap(HybridBinarizer(src)))
            val text = res.text
            val fmt = res.barcodeFormat.name
            runOnUiThread { onCode(text, fmt) }
        } catch (e: Exception) {
            // no code in this frame
        } finally {
            reader.reset()
            img.close()
        }
    }

    private fun decodeUri(uri: Uri) {
        exec.execute {
            val res = decodeImage(uri)
            runOnUiThread {
                if (res != null) showResult(res.first, res.second, true)
                else Toast.makeText(this, R.string.no_code, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun decodeImage(uri: Uri): Pair<String, String>? {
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
            val r = reader.decodeWithState(BinaryBitmap(HybridBinarizer(src)))
            Pair(r.text, r.barcodeFormat.name)
        } catch (e: Exception) {
            null
        } finally {
            reader.reset()
        }
    }

    private fun onCode(text: String, fmt: String?) {
        if (paused) return
        if (batch) batchScan(text, fmt) else showResult(text, fmt, true)
    }

    // ---------- batch mode

    private fun batchScan(text: String, fmt: String?) {
        val now = SystemClock.elapsedRealtime()
        if (text == lastBatchText && now - lastBatchTime < 2500) {
            lastBatchTime = now   // same code still in view: ignore
            return
        }
        lastBatchText = text
        lastBatchTime = now
        vibrate()
        saveHistory(QrParser.parse(this, text, fmt))
        batchCount++
        batchLabel.text = getString(R.string.batch_scanned, batchCount)
        batchLabel.visibility = View.VISIBLE
        batchLabel.removeCallbacks(hideLabel)
        batchLabel.postDelayed(hideLabel, 1500)
    }

    private fun vibrate() {
        val v = getSystemService(VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            v.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(60)
        }
    }

    private fun saveHistory(p: QrResult) {
        // Incognito disables history; 2FA secrets are never written to disk.
        if (incognito || p.kind == QrKind.OTP) return
        val app = applicationContext
        dbExec.execute { HistoryStore.add(app, p.raw, p.kind.name, p.format) }
    }

    // ---------- result sheet

    private fun showResult(raw: String, fmt: String?, save: Boolean) {
        paused = true
        val p = QrParser.parse(this, raw, fmt)
        current = p
        otpRevealed = false
        if (save) saveHistory(p)
        bindSheet()
        overlay.found = true
        card.visibility = View.VISIBLE
        card.translationY = dp(300).toFloat()
        card.animate().translationY(0f).setDuration(260)
            .setInterpolator(DecelerateInterpolator()).start()
        previewView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    private fun bindSheet() {
        val p = current ?: return
        chip.text = p.title(this)
        val warns = if (p.kind == QrKind.URL) UrlTools.warnings(p.raw) else emptyList()
        warnView.visibility = if (warns.isEmpty()) View.GONE else View.VISIBLE
        warnView.text = warns.joinToString("\n") { "⚠ " + getString(it) }
        content.text = if (p.kind == QrKind.OTP && otpRevealed) p.raw else p.display
        val cleaned = p.kind == QrKind.URL && UrlTools.clean(p.raw.trim()) != p.raw.trim()
        noteView.visibility = if (cleaned) View.VISIBLE else View.GONE
        buildActions(p, cleaned)
    }

    private fun buildActions(p: QrResult, cleaned: Boolean) {
        actions.removeAllViews()
        val specs = ArrayList<Spec>()
        val t = p.raw.trim()
        when (p.kind) {
            QrKind.URL -> if (cleaned) {
                specs.add(Spec(R.drawable.ic_open, R.string.open_clean, true) {
                    Actions.view(this, UrlTools.clean(t))
                })
                specs.add(Spec(R.drawable.ic_open, R.string.open_original, false) {
                    Actions.view(this, t)
                })
            } else {
                specs.add(Spec(R.drawable.ic_open, R.string.open, true) { Actions.view(this, t) })
            }
            QrKind.OTP -> {
                specs.add(Spec(R.drawable.ic_open, R.string.open_2fa, true) { Actions.openPrimary(this, p) })
                specs.add(Spec(
                    if (otpRevealed) R.drawable.ic_eye_off else R.drawable.ic_eye,
                    if (otpRevealed) R.string.hide else R.string.reveal, false
                ) {
                    otpRevealed = !otpRevealed
                    bindSheet()
                })
            }
            QrKind.EMAIL -> specs.add(Spec(R.drawable.ic_mail, R.string.write_email, true) { Actions.openPrimary(this, p) })
            QrKind.PHONE -> specs.add(Spec(R.drawable.ic_call, R.string.call, true) { Actions.openPrimary(this, p) })
            QrKind.SMS -> specs.add(Spec(R.drawable.ic_sms, R.string.send_sms, true) { Actions.openPrimary(this, p) })
            QrKind.GEO -> specs.add(Spec(R.drawable.ic_place, R.string.open_maps, true) { Actions.openPrimary(this, p) })
            QrKind.CONTACT -> specs.add(Spec(R.drawable.ic_person_add, R.string.add_contact, true) { Actions.openPrimary(this, p) })
            QrKind.EVENT -> specs.add(Spec(R.drawable.ic_event, R.string.add_event, true) { Actions.openPrimary(this, p) })
            else -> {}
        }
        val hasMain = specs.isNotEmpty()
        specs.add(Spec(R.drawable.ic_copy, R.string.copy, !hasMain) { Actions.copy(this, p.copyValue) })
        specs.add(Spec(R.drawable.ic_share, R.string.share, false) { Actions.share(this, p.raw) })

        val perRow = if (specs.size == 4) 2 else 3
        specs.chunked(perRow).forEachIndexed { idx, rowSpecs ->
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            for (s in rowSpecs) {
                row.addView(tile(pal, s.icon, s.label, s.primary) { s.run() },
                    LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                        marginStart = dp(4)
                        marginEnd = dp(4)
                    })
            }
            actions.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                if (idx > 0) topMargin = dp(8)
            })
        }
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
}
