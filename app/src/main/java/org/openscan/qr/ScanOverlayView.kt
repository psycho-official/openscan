package org.openscan.qr

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.TypedValue
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator

class ScanOverlayView(context: Context) : View(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    /** Accent color; set before the view is laid out. */
    var accent: Int = 0xFF00E5FF.toInt()
    private val frame = RectF()
    private val dim = Path().apply { fillType = Path.FillType.EVEN_ODD }
    private val corners = Path()
    private var progress = 0f

    var hint: String = ""
        set(value) {
            field = value
            invalidate()
        }

    var found: Boolean = false
        set(value) {
            field = value
            updateAnim()
            invalidate()
        }

    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xB3000000.toInt()
        style = Paint.Style.FILL
    }
    private val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(5f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = dp(3f)
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, 15f, resources.displayMetrics
        )
    }

    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1800
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
        interpolator = AccelerateDecelerateInterpolator()
        addUpdateListener {
            progress = it.animatedValue as Float
            invalidate()
        }
    }

    private fun updateAnim() {
        if (!found && isAttachedToWindow) {
            if (!anim.isStarted) anim.start()
        } else {
            anim.cancel()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateAnim()
    }

    override fun onDetachedFromWindow() {
        anim.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val side = minOf(w, h) * 0.68f
        val cx = w / 2f
        val top = h * 0.40f - side / 2f
        frame.set(cx - side / 2f, top, cx + side / 2f, top + side)

        dim.reset()
        dim.addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
        dim.addRoundRect(frame, dp(28f), dp(28f), Path.Direction.CW)

        val l = frame.left
        val t = frame.top
        val r = frame.right
        val b = frame.bottom
        val rad = dp(28f)
        val len = dp(44f)
        corners.reset()
        corners.moveTo(l, t + len); corners.lineTo(l, t + rad)
        corners.quadTo(l, t, l + rad, t); corners.lineTo(l + len, t)
        corners.moveTo(r - len, t); corners.lineTo(r - rad, t)
        corners.quadTo(r, t, r, t + rad); corners.lineTo(r, t + len)
        corners.moveTo(r, b - len); corners.lineTo(r, b - rad)
        corners.quadTo(r, b, r - rad, b); corners.lineTo(r - len, b)
        corners.moveTo(l + len, b); corners.lineTo(l + rad, b)
        corners.quadTo(l, b, l, b - rad); corners.lineTo(l, b - len)

        linePaint.shader = LinearGradient(
            frame.left, 0f, frame.right, 0f,
            intArrayOf(accent and 0x00FFFFFF, accent, accent and 0x00FFFFFF),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawPath(dim, dimPaint)
        cornerPaint.color = if (found) accent else Color.WHITE
        canvas.drawPath(corners, cornerPaint)
        if (!found) {
            val y = frame.top + dp(14f) + (frame.height() - dp(28f)) * progress
            canvas.drawLine(frame.left + dp(12f), y, frame.right - dp(12f), y, linePaint)
            if (hint.isNotEmpty()) {
                canvas.drawText(hint, width / 2f, frame.bottom + dp(44f), textPaint)
            }
        }
    }
}
