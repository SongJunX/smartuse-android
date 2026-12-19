package dev.smartuse.android

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams as Params

/** A non-interactive cursor surface. Movement never requests screen content or contacts a server. */
internal class PointerView(context: Context) : View(context) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private val motion = PointerMotion(resources.displayMetrics.density)
    private val offset = IntArray(2)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND }
    private val arrow = Path().apply {
        moveTo(0f, 0f)
        lineTo(3f, 28f)
        lineTo(10.4f, 21.4f)
        lineTo(16f, 33f)
        lineTo(22.6f, 30f)
        lineTo(17.2f, 18.2f)
        lineTo(27.6f, 17.7f)
        close()
    }
    private var pulseStart = -1L
    private var accepted = false
    private var shown = false

    fun show() {
        if (shown) return
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        val params = Params(Params.MATCH_PARENT, Params.MATCH_PARENT, Params.TYPE_ACCESSIBILITY_OVERLAY,
            Params.FLAG_NOT_TOUCHABLE or Params.FLAG_NOT_FOCUSABLE or Params.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            if (android.os.Build.VERSION.SDK_INT >= 30) setFitInsetsTypes(0)
        }
        wm.addView(this, params)
        shown = true
    }

    fun close() {
        if (shown) runCatching { wm.removeViewImmediate(this) }
        shown = false
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        motion.resize(w, h)
    }

    fun position(): PixelPoint {
        getLocationOnScreen(offset)
        return PixelPoint(motion.point.x + offset[0], motion.point.y + offset[1])
    }

    fun moveTo(x: Float, y: Float) {
        getLocationOnScreen(offset)
        motion.place(x - offset[0], y - offset[1])
        invalidate()
    }

    fun drag(dx: Float, dy: Float, elapsedMs: Long) {
        pulseStart = -1
        motion.drag(dx, dy, elapsedMs)
        postInvalidateOnAnimation()
    }

    fun nudge(move: PointerCommand.Move) {
        motion.nudge(move)
        invalidate()
    }

    fun pulse(success: Boolean) {
        accepted = success
        pulseStart = SystemClock.uptimeMillis()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val density = resources.displayMetrics.density
        val tip = motion.point
        val progress = if (pulseStart < 0) 1f else ((SystemClock.uptimeMillis() - pulseStart) / 300f).coerceAtMost(1f)
        canvas.save()
        canvas.translate(tip.x, tip.y)
        canvas.scale(density, density)
        if (progress < 1f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = if (accepted) mint else red
            paint.alpha = ((1f - progress) * 255).toInt()
            canvas.drawCircle(0f, 0f, 7f + progress * 27f, paint)
            postInvalidateOnAnimation()
        }
        // The body flips near an edge, while the exact tap point stays put.
        canvas.scale(if (tip.x + 31 * density > width) -1f else 1f,
            if (tip.y + 36 * density > height) -1f else 1f)
        paint.style = Paint.Style.STROKE
        paint.color = 0x8a121b34.toInt()
        paint.strokeWidth = 6f
        canvas.drawPath(arrow, paint)
        paint.color = white
        paint.strokeWidth = 4f
        canvas.drawPath(arrow, paint)
        paint.style = Paint.Style.FILL
        paint.color = blue
        canvas.drawPath(arrow, paint)
        paint.color = mint
        canvas.drawCircle(6.6f, 10.8f, 2.4f, paint)
        canvas.restore()
    }
}
