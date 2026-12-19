package dev.smartuse.android

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.*
import kotlin.math.*

internal val blue = 0xff3458f6.toInt()
internal val ink = 0xff121b34.toInt()
internal val mist = 0xfff5f7fc.toInt()
internal val cool = 0xff586783.toInt()
internal val haze = 0xffe9eeff.toInt()
internal val mint = 0xff37d5ae.toInt()
internal val teal = 0xff007858.toInt()
internal val red = 0xffb52945.toInt()
internal val white = Color.WHITE
internal const val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
internal const val full = ViewGroup.LayoutParams.MATCH_PARENT

internal fun Context.dp(n: Int): Int = (n * resources.displayMetrics.density).roundToInt()
internal fun View.pad(x: Int, y: Int = x) = setPadding(context.dp(x), context.dp(y), context.dp(x), context.dp(y))

internal fun Context.round(fill: Int, radius: Int = 20, edge: Int? = null) = GradientDrawable().apply {
    setColor(fill)
    cornerRadius = dp(radius).toFloat()
    edge?.let { setStroke(dp(1), it) }
}

internal fun View.action(fill: Int = white, radius: Int = 18, onTap: () -> Unit) {
    background = RippleDrawable(ColorStateList.valueOf(0x21658eff), context.round(fill, radius), null)
    filterTouchesWhenObscured = true
    isFocusable = true
    setOnClickListener { onTap() }
}

internal fun Context.label(value: String, sp: Int = 15, color: Int = ink, weight: Int = 500) = TextView(this).apply {
    text = value
    textSize = sp.toFloat()
    setTextColor(color)
    typeface = Typeface.create(Typeface.DEFAULT, weight, false)
    setLineSpacing(dp(2).toFloat(), 1f)
    letterSpacing = -0.015f
}

internal fun Context.button(value: String, fill: Int = blue, color: Int = white, onTap: () -> Unit) =
    label(value, 15, color, 700).apply {
        gravity = Gravity.CENTER
        pad(12, 10)
        minHeight = dp(48)
        action(fill, 16, onTap)
    }

internal fun Context.field(placeholder: String, limit: Int = 400) = EditText(this).apply {
    hint = placeholder
    textSize = 16f
    setTextColor(ink)
    setHintTextColor(0xff697896.toInt())
    pad(14, 12)
    minHeight = dp(50)
    background = round(white, 16)
    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    isSingleLine = true
    isSaveEnabled = false
    importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
    imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
    filters = arrayOf(InputFilter.LengthFilter(limit))
}

internal fun Context.stack(horizontal: Boolean = false) = LinearLayout(this).apply {
    orientation = if (horizontal) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
    gravity = if (horizontal) Gravity.CENTER_VERTICAL else Gravity.CENTER_HORIZONTAL
}

internal fun <T : View> LinearLayout.put(
    child: T, width: Int = full, height: Int = wrap, weight: Float = 0f, top: Int = 0, left: Int = 0,
): T {
    addView(child, LinearLayout.LayoutParams(width, height, weight).apply {
        topMargin = context.dp(top)
        marginStart = context.dp(left)
    })
    return child
}

internal fun Context.composer(box: EditText, submit: () -> Unit): LinearLayout = stack(true).apply {
    background = round(white, 23, 0xffdce3fa.toInt())
    pad(5)
    put(box, 0, weight = 1f)
    box.setOnEditorActionListener { _, actionId, _ ->
        (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE).also { if (it) submit() }
    }
    put(button("↑", onTap = submit).apply {
        contentDescription = tr(R.string.review_command)
        textSize = 24f
        pad(0)
    }, dp(48), dp(48))
}

/** A small original waveform used at three scales, with no image dependencies. */
internal class Wave @JvmOverloads constructor(context: Context, private val halo: Boolean = false) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val rings = intArrayOf(0x44759afe, 0x227598ff, 0x147598ff)
    private val bars = floatArrayOf(.09f, .29f, .50f, .23f, .115f)
    private lateinit var glow: RadialGradient
    private lateinit var core: LinearGradient
    private var phase = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w <= 0 || h <= 0) return
        val x = w / 2f
        val y = h / 2f
        val r = min(x, y) * if (halo) 0.635f else .98f
        glow = RadialGradient(x, y, r * 1.58f, 0x6c779fff, 0x00779fff, Shader.TileMode.CLAMP)
        core = LinearGradient(x - r, y - r, x + r, y + r,
            intArrayOf(0xff55aaff.toInt(), 0xff365fff.toInt(), 0xff3a21c7.toInt()), null, Shader.TileMode.CLAMP)
    }

    private var pulse: ValueAnimator? = null

    fun listen() {
        pulse?.cancel()
        pulse = ValueAnimator.ofFloat(0f, (2*PI).toFloat()).apply {
            duration = 1000
            repeatCount = ValueAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener { phase = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        pulse?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val x = width / 2f
        val y = height / 2f
        val r = min(x, y) * if (halo) 0.635f else .98f
        paint.shader = null
        if (halo) {
            paint.style = Paint.Style.FILL
            paint.shader = glow
            canvas.drawCircle(x, y, r * 1.58f, paint)
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = context.dp(1).toFloat()
            for ((i, c) in rings.withIndex()) {
                paint.color = c
                canvas.drawCircle(x, y, r * (1.12f + i * .19f + 0.025f * sin(phase)), paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = mint
            canvas.drawCircle(x + r * 1.16f, y - r * .61f, r * .074f, paint)
            paint.color = 0xff88a8ff.toInt()
            canvas.drawCircle(x - r * 1.23f, y + r * .41f, r * .045f, paint)
        }
        paint.style = Paint.Style.FILL
        paint.shader = core
        canvas.drawCircle(x, y, r, paint)
        paint.shader = null
        canvas.rotate(10.9f, x, y)
        paint.strokeWidth = r * .155f
        for ((i, h) in bars.withIndex()) {
            val dx = x + (i - 2) * r * .225f
            val dy = r * if (pulse == null) h else h * (.95f + .33f * sin(phase + i)) + .04f
            paint.color = if (i == 4) 0xff7effdb.toInt() else white
            canvas.drawLine(dx, y - dy, dx, y + dy, paint)
        }
    }
}

internal class Symbol @JvmOverloads constructor(context: Context, private val index: Int = 0, private val active: Boolean = false) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (active) white else blue
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 1.9f
    }
    override fun onDraw(canvas: Canvas) {
        canvas.scale(width/28f, height/28f)
        when (index) {
            0 -> {
                canvas.drawArc(6f, 3f, 22f, 19f, 132f, 276f, false, paint)
                canvas.drawLine(8.7f, 17f, 10.6f, 20.6f, paint)
                canvas.drawLine(19.3f, 17f, 17.4f, 20.6f, paint)
                canvas.drawLine(11f, 20.6f, 17f, 20.6f, paint)
                canvas.drawLine(12f, 24f, 16f, 24f, paint)
            }
            1 -> {
                canvas.drawLine(9f, 21f, 9f, 7f, paint)
                canvas.drawLine(9f, 7f, 22f, 4f, paint)
                canvas.drawLine(22f, 4f, 22f, 18f, paint)
                canvas.drawOval(3f, 18f, 9f, 24f, paint)
                canvas.drawOval(16f, 15f, 22f, 21f, paint)
            }
            2 -> {
                canvas.drawCircle(14f, 14f, 10f, paint)
                canvas.drawCircle(14f, 14f, 5f, paint)
                canvas.drawPoint(14f, 14f, paint)
            }
        }
    }
}
