package dev.smartuse.android

import java.util.Locale
import kotlin.math.hypot

/** Screen pixels, with the arrow tip as the hotspot. Slow motion stays pixel-precise. */
internal data class PixelPoint(val x: Float, val y: Float)

internal class PointerMotion(private val density: Float) {
    var point = PixelPoint(0f, 0f)
        private set
    private var width = 0
    private var height = 0

    fun resize(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val x = if (width == 0) .5f else point.x / width
        val y = if (height == 0) .4f else point.y / height
        width = w
        height = h
        place(x * w, y * h)
    }

    fun place(x: Float, y: Float) {
        if (!x.isFinite() || !y.isFinite()) return
        point = PixelPoint(x.coerceIn(0f, (width - 1).coerceAtLeast(0).toFloat()),
            y.coerceIn(0f, (height - 1).coerceAtLeast(0).toFloat()))
    }

    fun drag(dx: Float, dy: Float, elapsedMs: Long) {
        val speed = hypot(dx, dy) / density / elapsedMs.coerceIn(5, 90)
        val gain = 1f + (speed * 4.2f).coerceIn(0f, 4.6f)
        place(point.x + dx * gain, point.y + dy * gain)
    }

    fun nudge(move: PointerCommand.Move) {
        if (move.dx == 0 && move.dy == 0) place(width * .5f, height * .5f)
        else place(point.x + density * move.dx, point.y + density * move.dy)
    }
}

/** These commands come only from local user input. A model response has no coordinate operation. */
internal sealed interface PointerCommand {
    data class Move(val dx: Int, val dy: Int) : PointerCommand
    data class Locate(val label: String) : PointerCommand
    data object Click : PointerCommand

    companion object {
        private val movement = Regex(
            """^(?:(?:move(?: the (?:pointer|cursor))?|마우스|포인터)\s+)?(left|right|up|down|왼쪽|오른쪽|위|아래)(?:으로|로)?(?:\s*(\d{1,3}))?(?:\s*(?:이동|움직여|움직여줘))?$""",
            RegexOption.IGNORE_CASE
        )
        private val findEn = Regex("""^(?:move(?: the (?:pointer|cursor))? to|point (?:to|at))\s+(.+)$""", RegexOption.IGNORE_CASE)
        private val findKo = Regex("""^(.+?)(?:으로|로)\s*(?:이동|이동해줘|이동해 줘|움직여줘)$""")

        fun parse(value: String): PointerCommand? {
            val raw = value.trim().trimEnd('!', '.', '?', '。').trim()
            val words = raw.lowercase(Locale.ROOT).replace(Regex("""\s+"""), " ")
            if (words in setOf("click", "click here", "tap here", "click pointer", "클릭", "여기 클릭", "여기 눌러", "여기 눌러줘")) return Click
            if (words in setOf("center", "centre", "center pointer", "move to center", "가운데", "중앙", "가운데로 이동")) return Move(0, 0)
            // Keep existing bare up/down words for scrolling.
            if (words in setOf("up", "down", "위", "아래", "위로", "아래로")) return null
            val match = movement.matchEntire(words)
            if (match != null) {
                val amount = match.groupValues[2].toIntOrNull()?.coerceIn(1, 500) ?: 48
                return when (match.groupValues[1]) {
                    "left", "왼쪽" -> Move(-amount, 0)
                    "right", "오른쪽" -> Move(amount, 0)
                    "up", "위" -> Move(0, -amount)
                    else -> Move(0, amount)
                }
            }
            val label = findEn.matchEntire(raw)?.groupValues?.get(1) ?: findKo.matchEntire(raw)?.groupValues?.get(1)
            return label?.trim()?.takeIf { it.isNotEmpty() }?.let(::Locate)
        }
    }
}
