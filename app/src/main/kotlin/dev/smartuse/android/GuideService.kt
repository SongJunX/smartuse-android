package dev.smartuse.android

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import java.util.concurrent.Executors

class GuideService : AccessibilityService() {
    companion object {
        internal var instance: GuideService? = null
            private set
        internal var onChanged: (() -> Unit)? = null

        private data class Pending(
            val app: ComponentName,
            val label: String,
            val server: Gateway?,
            val deadline: Long,
        )

        private var pending: Pending? = null
        private val mainQueue = Handler(Looper.getMainLooper())
        private val forget = Runnable { pending = null }

        internal fun clearPending() {
            mainQueue.removeCallbacks(forget)
            pending = null
        }

        // A service reconnect or boot must never silently restore a previous session.
        internal fun prepare(app: ComponentName, label: String, server: Gateway?) {
            clearPending()
            pending = Pending(app, label, server, SystemClock.elapsedRealtime() + 120_000)
            mainQueue.postDelayed(forget, 120_000)
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private val requests = Executors.newSingleThreadExecutor()
    private var target = ""
    private var expiresAt = 0L
    private var generation = 0L
    private var gateway: Gateway? = null
    private var controls: Controls? = null
    private var pointer: PointerView? = null
    private var voiceTicket = 0L
    private var inFlight: java.util.concurrent.Future<*>? = null
    private var pendingTouch = false
    internal val running get() = controls != null

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (running) collapse()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        val start = pending
        clearPending()
        if (start != null && SystemClock.elapsedRealtime() < start.deadline) {
            runCatching {
                begin(start.app.packageName, start.label, start.server)
                if (running) startActivity(Intent.makeMainActivity(start.app).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { stop(); notifyUser(tr(R.string.launch_failed)) }
        }
        onChanged?.invoke()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = stop()
    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        requests.shutdownNow()
        super.onDestroy()
    }

    private fun disconnect() {
        if (instance === this) instance = null
        stop()
    }

    internal fun begin(pkg: String, title: String, server: Gateway?) {
        require(instance === this && !Commands.forbidden(pkg) && pkg != packageName)
        stop()
        target = pkg
        gateway = server
        expiresAt = SystemClock.elapsedRealtime() + 300_000L
        pointer = PointerView(this)
        controls = Controls(this, title, server != null)
        pointer?.show()
        controls?.pad()
        tick.run()
        onChanged?.invoke()
    }

    internal fun stop() {
        cancel()
        main.removeCallbacks(tick)
        controls?.close()
        pointer?.close()
        pointer = null
        controls = null
        gateway = null
        target = ""
        pendingTouch = false
        expiresAt = 0
        onChanged?.invoke()
    }

    private fun cancel() {
        generation++
        inFlight?.cancel(true)
        inFlight = null
        voiceTicket = 0L
    }

    internal fun collapse() {
        cancel()
        controls?.pad()
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!ready()) return
            controls?.time(((expiresAt - SystemClock.elapsedRealtime()) / 1000).coerceAtLeast(0L))
            main.postDelayed(this, 1000)
        }
    }

    private fun ready(): Boolean {
        if (!running) return false
        if (SystemClock.elapsedRealtime() >= expiresAt || getSystemService(KeyguardManager::class.java).isDeviceLocked ||
            !getSystemService(PowerManager::class.java).isInteractive) {
            stop()
            return false
        }
        return true
    }

    // No binder round trip, tree query or network call on the movement path.
    internal fun drag(dx: Float, dy: Float, elapsedMs: Long) {
        pointer?.drag(dx, dy, elapsedMs)
    }

    internal fun click() = click(null, null)

    private fun click(expected: Snapshot?, approvedPoint: PixelPoint?) {
        val cursor = pointer ?: return
        if (!ready() || pendingTouch) return
        try {
            val point = cursor.position()
            if (controls?.covers(point) != false) block(R.string.move_panel)
            val screen = Screen(target, this)
            if (expected != null && (screen.snapshot() != expected || approvedPoint != point)) {
                block(R.string.changed_screen)
            }
            screen.authorizePoint(point)
            if (!ready()) return
            val path = Path().apply { moveTo(point.x, point.y) }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 42)).build()
            val callback = object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription) = finish(true)
                override fun onCancelled(gestureDescription: GestureDescription) = finish(false)
                fun finish(ok: Boolean) {
                    if (cursor !== pointer) return
                    pendingTouch = false
                    cursor.pulse(ok)
                    if (!ok) notifyUser(tr(R.string.action_rejected))
                }
            }
            pendingTouch = dispatchGesture(gesture, callback, main)
            if (!pendingTouch) block(R.string.action_rejected)
        } catch (why: Refused) {
            cursor.pulse(false)
            notifyUser(description(why))
        } catch (_: Exception) {
            cursor.pulse(false)
            notifyUser(tr(R.string.action_rejected))
        }
    }

    private fun notifyUser(message: String) {
        if (controls?.warning(message) != true) Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    internal fun listen() {
        if (!ready()) return
        cancel()
        voiceTicket = SystemClock.elapsedRealtimeNanos()
        controls?.bubble()
        runCatching {
            startActivity(Intent(this, ListenActivity::class.java)
                .putExtra("ticket", voiceTicket)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS))
        }.onFailure { controls?.prompt(message = tr(R.string.voice_failed)) }
    }

    internal fun voiceResult(ticket: Long, words: String?) {
        if (ticket != voiceTicket || !ready()) return
        voiceTicket = 0L
        if (words == null) return collapse()
        if (Commands.isStop(words)) return stop()
        submit(words, ai = false)
    }

    internal fun submit(raw: String, ai: Boolean) {
        val goal = raw.trim()
        if (goal.isEmpty() || !ready()) return
        if (Commands.isStop(goal)) return stop()
        cancel()
        val revision = generation
        val command = if (ai) null else PointerCommand.parse(goal)
        if (command is PointerCommand.Move) {
            pointer?.nudge(command)
            controls?.pad()
            return
        }
        controls?.waiting(tr(R.string.checking_screen))
        resolveWhenFocused(revision, goal, command, ai, 0)
    }

    /** Wait only while the IME or speech dialog is handing focus back to the selected app. */
    private fun resolveWhenFocused(revision: Long, goal: String, command: PointerCommand?, ai: Boolean, attempt: Int) {
        main.postDelayed({
            guard(revision, goal) {
                val screen = try {
                    Screen(target, this)
                } catch (why: Refused) {
                    if (attempt < 5 && why.reason in setOf(R.string.bring_to_front, R.string.wrong_app, R.string.close_windows)) {
                        resolveWhenFocused(revision, goal, command, ai, attempt + 1)
                        return@guard
                    }
                    throw why
                }
                val snap = screen.snapshot()
                if (command == PointerCommand.Click) {
                    val point = pointer?.position() ?: return@guard
                    screen.authorizePoint(point)
                    controls?.avoid(point.y)
                    controls?.confirmClick {
                        guard(revision) {
                            click(snap, point)
                            collapse()
                        }
                    }
                } else if (!ai) {
                    val local = if (command is PointerCommand.Locate) "find ${command.label}" else goal
                    val step = Commands.local(local, snap.items)
                    if (step.op == Op.FIND) {
                        execute(revision, snap, step)
                    } else {
                        step.item?.let { aim(screen.bounds(it)) }
                        confirm(revision, snap, step)
                    }
                } else {
                    val server = gateway ?: block(R.string.connect_first)
                    val request = Gateway.payload(goal, snap.items)
                    controls?.review(server.origin, goal, snap.items) {
                        guard(revision) {
                            if (snap != Screen(target, this).snapshot()) block(R.string.changed_screen)
                            send(revision, server, request, snap)
                        }
                    }
                }
            }
        }, if (attempt == 0) 55 else 85)
    }

    private fun send(revision: Long, server: Gateway, payload: String, snap: Snapshot) {
        controls?.waiting(tr(R.string.asking_ai))
        inFlight = requests.submit {
            val result = runCatching { server.suggest(payload, snap.items) }
            main.post {
                guard(revision) {
                    val suggestion = result.getOrThrow()
                    val step = suggestion.step
                    if (step == null) controls?.prompt(message = tr(R.string.ai_answer, suggestion.note))
                    else {
                        val screen = Screen(target, this)
                        if (screen.snapshot() != snap) block(R.string.changed_screen)
                        step.item?.let { aim(screen.bounds(it)) }
                        confirm(revision, snap, step, ai = true)
                    }
                }
            }
        }
    }

    private fun confirm(revision: Long, snap: Snapshot, step: Step, ai: Boolean = false) {
        if (step.op == Op.STOP) return stop()
        controls?.confirm(step, ai) { guard(revision) { execute(revision, snap, step) } }
    }

    private fun aim(rect: Rect) {
        pointer?.moveTo(rect.exactCenterX(), rect.exactCenterY())
        controls?.avoid(rect.exactCenterY())
    }

    private fun execute(revision: Long, snap: Snapshot, step: Step) {
        if (revision != generation || !ready()) return
        cancel()
        var mark: Rect? = null
        val screen = Screen(target, this)
        val accepted = screen.apply(snap, step) { mark = it }
        if (!accepted) block(R.string.action_rejected)
        step.item?.let { aim(screen.bounds(it)) }
        controls?.pad()
        mark?.let { controls?.outline(it) }
        if (step.op != Op.FIND) pointer?.pulse(true)
    }

    private inline fun guard(revision: Long, goal: String = "", task: () -> Unit) {
        if (revision != generation || !ready()) return
        try {
            task()
        } catch (why: Refused) {
            controls?.prompt(words = goal, message = description(why))
        } catch (_: Exception) {
            controls?.prompt(words = goal, message = tr(R.string.request_failed))
        }
    }
}
