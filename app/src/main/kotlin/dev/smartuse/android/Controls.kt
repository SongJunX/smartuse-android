package dev.smartuse.android

import android.annotation.SuppressLint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams as Params
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs

internal class Controls(
    private val service: GuideService,
    private val title: String,
    private val ai: Boolean,
) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val ime = service.getSystemService(InputMethodManager::class.java)
    private var view: View? = null
    private var trackpad: Trackpad? = null
    private var mark: View? = null
    private var clock: TextView? = null
    private var remaining = 300L
    private val width get() = service.resources.displayMetrics.widthPixels
    private val height get() = service.resources.displayMetrics.heightPixels
    private var pointX = width - service.dp(72)
    private var pointY = height / 3
    private var dockTop = false

    fun avoid(y: Float) {
        if (y > height * .62f) dockTop = true
        if (y < height * .38f) dockTop = false
    }

    fun covers(point: PixelPoint): Boolean {
        val panel = view ?: return true
        if (!panel.isAttachedToWindow || panel.width == 0) return true
        val location = IntArray(2)
        panel.getLocationOnScreen(location)
        return Rect(location[0], location[1], location[0] + panel.width, location[1] + panel.height)
            .contains(point.x.toInt(), point.y.toInt())
    }

    fun warning(message: String): Boolean {
        val pad = trackpad ?: return false
        pad.warning(message)
        return true
    }

    fun time(seconds: Long) {
        remaining = seconds
        clock?.text = service.getString(R.string.remaining_time, seconds / 60, seconds % 60)
    }

    fun close() {
        view?.let {
            if (it.hasWindowFocus()) ime.hideSoftInputFromWindow(it.windowToken, 0)
            runCatching { wm.removeViewImmediate(it) }
        }
        mark?.let { runCatching { wm.removeViewImmediate(it) } }
        mark = null
        trackpad = null
        clock = null
        view = null
    }

    private fun params(w: Int, h: Int) = Params(w, h, Params.TYPE_ACCESSIBILITY_OVERLAY,
        Params.FLAG_NOT_FOCUSABLE or Params.FLAG_NOT_TOUCH_MODAL or Params.FLAG_SECURE, PixelFormat.TRANSLUCENT)

    @SuppressLint("ClickableViewAccessibility")
    fun bubble() = with(service) {
        close()
        val diameter = dp(58)
        val p = params(diameter, diameter).apply {
            gravity = Gravity.TOP or Gravity.START
            x = pointX.coerceIn(0, (this@Controls.width - diameter).coerceAtLeast(0))
            y = pointY.coerceIn(0, (this@Controls.height - diameter - dp(68)).coerceAtLeast(0))
        }
        val bubble = Wave(this).apply {
            contentDescription = tr(R.string.bubble_label)
            filterTouchesWhenObscured = true
            isFocusable = true
            setOnClickListener { collapse() }
            setOnLongClickListener { stop(); true }
        }
        var x0 = 0f
        var y0 = 0f
        var moving = false
        bubble.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    x0 = e.rawX - p.x
                    y0 = e.rawY - p.y
                    moving = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(e.rawX - x0 - p.x) > dp(7) || abs(e.rawY - y0 - p.y) > dp(7)) moving = true
                    if (moving) {
                        bubble.cancelLongPress()
                        bubble.isPressed = false
                        p.x = (e.rawX - x0).toInt().coerceIn(0, (this@Controls.width - diameter).coerceAtLeast(0))
                        p.y = (e.rawY - y0).toInt().coerceIn(0, (this@Controls.height - diameter - dp(68)).coerceAtLeast(0))
                        pointX = p.x
                        pointY = p.y
                        wm.updateViewLayout(bubble, p)
                    }
                }
            }
            moving
        }
        view = bubble
        wm.addView(bubble, p)
    }

    fun outline(bounds: Rect) = with(service) {
        val box = View(this).apply {
            background = round(0x232c68ff, 12).apply { setStroke(dp(3), blue) }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val p = params(full, full).apply {
            gravity = Gravity.TOP or Gravity.START
            flags = flags or Params.FLAG_NOT_TOUCHABLE
        }
        val canvas = android.widget.FrameLayout(this)
        canvas.addView(box, bounds.width() + dp(8), bounds.height() + dp(8))
        mark = canvas
        wm.addView(canvas, p)
        canvas.post {
            val offset = IntArray(2)
            canvas.getLocationOnScreen(offset)
            box.x = (bounds.left - offset[0] - dp(4)).toFloat()
            box.y = (bounds.top - offset[1] - dp(4)).toFloat()
        }
        canvas.postDelayed({
            if (mark === canvas && canvas.isAttachedToWindow) {
                wm.removeViewImmediate(canvas)
                mark = null
            }
        }, 2400)
        Unit
    }

    fun pad(): Unit = with(service) {
        sheet(trackpad = true) {
            val row = put(stack(true), top = 8)
            row.put(Trackpad(service).apply {
                this@Controls.trackpad = this
                onMove = service::drag
                setOnClickListener { service.click() }
            }, 0, dp(106), weight = 1f)
            val buttons = row.put(stack(), dp(88), left = 8)
            buttons.put(button(tr(R.string.voice_button), blue, white) { listen() })
            buttons.put(button(tr(R.string.keyboard), white, blue) { prompt() }, top = 6)
        }
    }

    private fun sheet(trackpad: Boolean = false, body: LinearLayout.(Params) -> Unit) = with(service) {
        close()
        val p = params((width - dp(24)).coerceIn(dp(200), dp(430)), wrap).apply {
            gravity = Gravity.CENTER_HORIZONTAL or if (dockTop) Gravity.TOP else Gravity.BOTTOM
            y = dp(12) + if (android.os.Build.VERSION.SDK_INT >= 30) {
                val insets = wm.currentWindowMetrics.windowInsets.getInsets(android.view.WindowInsets.Type.systemBars())
                if (dockTop) insets.top else insets.bottom
            } else 0
            // The pad contains just its controls and the selected app name.
            // Text, credentials and approval prompts always remain capture-protected.
            if (trackpad) flags = flags and Params.FLAG_SECURE.inv()
            @Suppress("DEPRECATION")
            softInputMode = Params.SOFT_INPUT_ADJUST_RESIZE
        }
        val root = stack().apply {
            background = round(mist, 24, 0xffc3d3ff.toInt())
            pad(14, 12)
        }
        val header = root.put(stack(true))
        header.put(Wave(this), dp(26), dp(26))
        header.put(label(title, 14, ink, 700).apply { maxLines = 1 }, 0, weight = 1f, left = 7)
        clock = header.put(label("", 13, cool, 600), wrap)
        time(remaining)
        if (trackpad) {
            header.put(button(if (dockTop) "↓" else "↑", white, blue) {
                dockTop = !dockTop
                this@Controls.pad()
            }.apply {
                contentDescription = tr(R.string.flip_panel)
                textSize = 17f
                pad(8, 2)
                minWidth = dp(38)
                minHeight = dp(40)
            }, wrap, left = 6)
        }
        header.put(button(tr(if (trackpad) R.string.collapse else R.string.pad), haze, blue) {
            if (trackpad) bubble() else collapse()
        }.apply { textSize = 13f; pad(10, 7); minHeight = dp(40) }, wrap, left = 6)
        header.put(button(tr(R.string.stop), 0xffffe7ec.toInt(), red) { stop() }.apply { textSize = 13f; pad(10, 7); minHeight = dp(40) }, wrap, left = 6)
        root.body(p)
        view = root
        wm.addView(root, p)
    }

    fun prompt(words: String = "", message: String = "") = with(service) {
        sheet { p ->
            if (message.isNotEmpty()) {
                val note = label(message, 14, cool)
                val container = ScrollView(this@with)
                container.addView(note)
                put(container, height = if (message.length > 80) dp(102) else wrap, top = 10)
            }
            val box = field(tr(R.string.command_hint)).apply {
                setText(words)
                setSelection(words.length)
            }
            p.flags = p.flags and Params.FLAG_NOT_FOCUSABLE.inv()
            p.softInputMode = p.softInputMode or Params.SOFT_INPUT_STATE_ALWAYS_HIDDEN
            box.setOnClickListener { ime.showSoftInput(box, InputMethodManager.SHOW_IMPLICIT) }
            put(composer(box) { submit(box.text.toString(), false) }, top = 10)
            val row = put(stack(true), top = 10)
            row.put(button(tr(R.string.voice_button), haze, blue) { listen() }, 0, weight = 1f)
            if (ai) row.put(button(tr(R.string.ask_ai), haze, blue) { submit(box.text.toString(), true) }, 0, weight = 1f, left = 6)
            row.put(button(tr(R.string.review_command)) { submit(box.text.toString(), false) }, 0, weight = 1f, left = 6)
        }
    }

    fun waiting(info: String) = with(service) {
        sheet { put(label(info, 15, cool, 600), top = 12) }
    }

    fun confirmClick(approved: () -> Unit) = confirmTitle(service.tr(R.string.tap_here), false, approved)

    fun confirm(step: Step, fromAI: Boolean, approved: () -> Unit) = confirmTitle(service.describe(step), fromAI, approved)

    private fun confirmTitle(actionTitle: String, fromAI: Boolean, approved: () -> Unit) = with(service) {
        sheet {
            put(label(if (fromAI) tr(R.string.ai_action) else tr(R.string.run_once), 13, blue, 700), top = 12)
            val text = label(actionTitle, 17, ink, 700)
            val scroll = ScrollView(this@with).apply { addView(text) }
            put(scroll, height = if (actionTitle.length > 54) dp(105) else wrap, top = 7)
            val bar = put(stack(true), top = 14)
            bar.put(button(tr(R.string.cancel), white, cool) { collapse() }, 0, weight = 1f)
            bar.put(button(tr(R.string.run_action), onTap = approved), 0, weight = 1f, left = 10)
        }
    }

    fun review(origin: String, goal: String, items: List<Item>, approved: () -> Unit) = with(service) {
        sheet {
            put(label(tr(R.string.review_title, items.size), 15, ink, 700), top = 12)
            put(label(origin, 13, blue, 600), top = 4)
            val payload = buildString {
                appendLine(tr(R.string.review_goal, goal))
                appendLine(tr(R.string.review_device))
                items.forEach { appendLine("${it.id}. ${it.label}${if (it.editable) " " + tr(R.string.review_editable) else ""}") }
            }
            val content = label(payload, 14, cool)
            val scroll = ScrollView(this@with).apply { addView(content) }
            put(scroll, height = minOf(this@Controls.height / 4, dp(190)), top = 10)
            val bar = put(stack(true), top = 14)
            bar.put(button(tr(R.string.cancel), white, cool) { collapse() }, 0, weight = 1f)
            bar.put(button(tr(R.string.send), onTap = approved), 0, weight = 1f, left = 10)
        }
    }
}
