package dev.smartuse.android

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.accessibility.AccessibilityNodeInfo as Node
import android.view.accessibility.AccessibilityWindowInfo as Window

/** Keep this value for confirmation, never a live Android node. */
internal data class Snapshot(
    val owner: String,
    val windowId: Int,
    val items: List<Item>,
    val scrollPaths: List<String>,
)

internal class Screen(private val owner: String, private val service: AccessibilityService) {
    private val controls = Regex("[\\p{Cc}\\p{Cf}]+")
    private val items = mutableListOf<Item>()
    private val targets = mutableMapOf<Int, Node>()
    private val buttons = mutableMapOf<Int, Node>()
    private val riskyButtons = mutableSetOf<Node>()
    private val excluded = mutableListOf<Rect>()
    private val frame = Rect()
    private val scrolls = linkedMapOf<String, Node>()
    private var visited = 0
    private val snap: Snapshot

    init {
        val visible = service.windows
        val active = visible.firstOrNull { it.isActive && it.type == Window.TYPE_APPLICATION }
            ?: block(R.string.bring_to_front)
        if (!active.isFocused || visible.any { it.type == Window.TYPE_SYSTEM && it.isFocused }) {
            block(R.string.close_windows)
        }
        val root = active.root ?: block(R.string.no_tree)
        if (root.packageName?.toString() != owner || Commands.forbidden(owner)) {
            block(R.string.wrong_app)
        }
        active.getBoundsInScreen(frame)
        if (!frame.intersect(root.bounds())) block(R.string.no_tree)
        for (window in visible) {
            if (window.id != active.id && window.layer > active.layer && window.type != Window.TYPE_ACCESSIBILITY_OVERLAY) {
                excluded += Rect().also(window::getBoundsInScreen)
            }
        }
        scan(root, "r", null, 0)
        val safe = items.map { if (buttons[it.id] in riskyButtons) it.copy(clickable = false) else it }
        snap = Snapshot(owner, active.id, safe, scrolls.keys.toList())
    }

    fun snapshot(): Snapshot = snap

    fun bounds(item: Item): Rect {
        if (item !in snap.items) block(R.string.changed_screen)
        return targets.getValue(item.id).bounds()
    }

    /** Validate against fresh bounds, even for manual clicks on custom-drawn content. */
    fun authorizePoint(point: PixelPoint) {
        val x = point.x.toInt()
        val y = point.y.toInt()
        if (!frame.contains(x, y) || excluded.any { it.contains(x, y) }) block(R.string.outside_target)
        if (riskyButtons.any { it.bounds().contains(x, y) }) block(R.string.sensitive_tap)
    }

    private fun scan(node: Node, path: String, parentButton: Node?, depth: Int) {
        if (++visited > 500 || depth > 36 || node.childCount > 300) block(R.string.too_complex)
        if (node.packageName?.toString() != owner) {
            if (node.isVisibleToUser) excluded += node.bounds()
            return
        }
        if (node.isPassword || (Build.VERSION.SDK_INT >= 34 && node.isAccessibilityDataSensitive) ||
            isSecret(node.inputType)) block(R.string.protected_field)
        val visible = node.isVisibleToUser
        val rect = node.bounds()
        val click = if (node.isClickable) node.takeIf { it.isEnabled && visible } else parentButton
        if (visible && !rect.isEmpty) {
            val raw = if (node.isEditable) node.hintText?.toString().orEmpty().ifBlank { service.tr(R.string.input_field) }
                else node.text?.toString().orEmpty().ifBlank { node.contentDescription?.toString().orEmpty() }
            val label = raw.replace(controls, " ").trim()
            if (Commands.restricted(label)) block(R.string.protected_screen)
            if (Commands.risky(label) || Commands.risky(node.contentDescription?.toString().orEmpty())) {
                if (click != null) riskyButtons.add(click) else excluded += rect
            }
            if (!node.isEnabled && (node.isEditable || node.isClickable)) excluded += rect
            if (node.isScrollable && node.isEnabled) scrolls["$path:${rect.flattenToString()}"] = node
            if (items.size < 60 && label.isNotBlank() && label.length <= 120) {
                val id = items.size + 1
                targets[id] = node
                if (click != null) buttons[id] = click
                items += Item(id, label, node.isEditable && node.isEnabled, node.isEditable && node.isFocused, click != null && node.isEnabled,
                    "$path:${node.className}:${rect.flattenToString()}:${click?.bounds()?.flattenToString()}")
            }
        }
        for (i in 0 until node.childCount) node.getChild(i)?.let { scan(it, "$path/$i", click, depth + 1) }
    }

    /** Re-scan immediately before each approved operation and fail closed if visible targets shifted. */
    fun apply(expected: Snapshot, step: Step, outline: (Rect) -> Unit): Boolean {
        if (snap != expected || (step.item != null && step.item !in snap.items)) block(R.string.changed_screen)
        Commands.check(step)
        val id = step.item?.id
        return when (step.op) {
            Op.FIND -> { outline(targets.getValue(id!!).bounds()); true }
            Op.TAP -> buttons.getValue(id!!).performAction(Node.ACTION_CLICK)
            Op.TYPE -> targets.getValue(id!!).performAction(Node.ACTION_SET_TEXT, Bundle().apply {
                putCharSequence(Node.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, step.text)
            })
            Op.UP, Op.DOWN -> {
                val direction = if (step.op == Op.UP) Node.ACTION_SCROLL_BACKWARD else Node.ACTION_SCROLL_FORWARD
                val main = scrolls.values.filter { node -> node.actionList.any { it.id == direction } }
                    .maxByOrNull { it.bounds().let { box -> box.width().toLong() * box.height() } }
                    ?: block(R.string.no_scroll)
                main.performAction(direction)
            }
            Op.BACK -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            Op.STOP -> false
        }
    }

    private fun Node.bounds() = Rect().also(::getBoundsInScreen)

    private fun isSecret(type: Int): Boolean {
        val style = type and InputType.TYPE_MASK_VARIATION
        return when (type and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_TEXT -> style == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                style == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD || style == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> style == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }
}
