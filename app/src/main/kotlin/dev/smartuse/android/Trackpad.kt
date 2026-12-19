package dev.smartuse.android

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.hypot

/** A relative touchpad. Lifting after a drag never activates a target. */
internal class Trackpad(context: Context) : LinearLayout(context) {
    var onMove: ((Float, Float, Long) -> Unit)? = null
    private val slop = minOf(ViewConfiguration.get(context).scaledTouchSlop.toFloat(), context.dp(4).toFloat())
    private val hint: TextView
    private val primary: TextView
    private var originX = 0f
    private var originY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var lastTime = 0L
    private var dragging = false
    private var canceled = false

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        filterTouchesWhenObscured = true
        isClickable = true
        isFocusable = true
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(ink, 0xff334d93.toInt()))
            .apply { cornerRadius = context.dp(18).toFloat() }
        with(context) {
            primary = put(label(tr(R.string.pad_title), 16, white, 700).apply { gravity = Gravity.CENTER })
            hint = put(label(tr(R.string.pad_subtitle), 13, 0xffadf4e3.toInt(), 600).apply {
                gravity = Gravity.CENTER
                accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
                pad(6, 0)
            }, top = 5)
        }
    }

    private val restore = Runnable {
        primary.visibility = VISIBLE
        hint.text = context.tr(R.string.pad_subtitle)
        hint.setTextColor(0xffadf4e3.toInt())
    }

    /** Android can suppress toasts while the selected app is in front. */
    fun warning(message: String) {
        removeCallbacks(restore)
        primary.visibility = GONE
        hint.setTextColor(0xffffd4db.toInt())
        hint.text = message
        postDelayed(restore, 3000)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (primary.visibility == GONE) {
                    removeCallbacks(restore)
                    restore.run()
                }
                originX = event.rawX
                originY = event.rawY
                lastX = originX
                lastY = originY
                lastTime = event.eventTime
                dragging = false
                canceled = false
                alpha = .88f
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                canceled = true
                alpha = 1f
            }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                if (canceled) return true
                val x = event.rawX
                val y = event.rawY
                if (hypot(x - originX, y - originY) > slop) dragging = true
                if (dragging) {
                    onMove?.invoke(x - lastX, y - lastY, event.eventTime - lastTime)
                    lastX = x
                    lastY = y
                    lastTime = event.eventTime
                }
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    alpha = 1f
                    if (!dragging && event.eventTime - event.downTime < 350L) performClick()
                }
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}
