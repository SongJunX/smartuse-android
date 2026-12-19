package dev.smartuse.android

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Intent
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
    }

    private val main = Handler(Looper.getMainLooper())
    private val requests = Executors.newSingleThreadExecutor()
    private var target = ""
    private var expiresAt = 0L
    private var generation = 0L
    private var gateway: Gateway? = null
    private var controls: Controls? = null
    private var voiceTicket = 0L
    private var inFlight: java.util.concurrent.Future<*>? = null
    internal val running get() = controls != null

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (running) collapse() // Drop pending approvals after a locale or display change.
    }

    override fun onServiceConnected() {
        instance = this
        onChanged?.invoke()
    }

    // No event text is examined. Screen reads happen only in response to an explicit request.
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
        controls = Controls(this, title, server != null)
        controls?.bubble()
        tick.run()
        onChanged?.invoke()
    }

    internal fun stop() {
        cancel()
        main.removeCallbacks(tick)
        controls?.close()
        controls = null
        gateway = null
        target = ""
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
        controls?.bubble()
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
        if (words != null && Commands.isStop(words)) stop() else controls?.prompt(words.orEmpty())
    }

    internal fun submit(raw: String, ai: Boolean) {
        val goal = raw.trim()
        if (goal.isEmpty() || !ready()) return
        if (Commands.isStop(goal)) return stop()
        cancel()
        val revision = generation
        controls?.waiting(tr(R.string.checking_screen))
        // Let the IME and our input window relinquish focus before reading the application.
        main.postDelayed({
            guard(revision) {
                val snap = Screen(target, this).snapshot()
                if (!ai) {
                    val step = Commands.local(goal, snap.items)
                    if (step.op == Op.FIND) execute(revision, snap, step)
                    else confirm(revision, snap, step)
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
        }, 420)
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
                    else confirm(revision, snap, step, ai = true)
                }
            }
        }
    }

    private fun confirm(revision: Long, snap: Snapshot, step: Step, ai: Boolean = false) {
        if (step.op == Op.STOP) return stop()
        controls?.confirm(step, ai) {
            guard(revision) { execute(revision, snap, step) }
        }
    }

    private fun execute(revision: Long, snap: Snapshot, step: Step) {
        if (revision != generation || !ready()) return
        cancel() // consume the approval once, even if the OS rejects the action
        var mark: android.graphics.Rect? = null
        val accepted = Screen(target, this).apply(snap, step) { mark = it }
        if (!accepted) block(R.string.action_rejected)
        controls?.bubble()
        mark?.let { controls?.outline(it) }
        if (step.op != Op.FIND) Toast.makeText(this, tr(R.string.action_requested), Toast.LENGTH_SHORT).show()
    }

    private inline fun guard(revision: Long, task: () -> Unit) {
        if (revision != generation || !ready()) return
        try {
            task()
        } catch (why: Refused) {
            controls?.prompt(message = description(why))
        } catch (_: Exception) {
            controls?.prompt(message = tr(R.string.request_failed))
        }
    }
}
