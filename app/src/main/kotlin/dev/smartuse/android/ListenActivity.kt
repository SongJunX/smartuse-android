package dev.smartuse.android

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/** The mic opens in a visible Activity only. The overlay itself never records. */
class ListenActivity : Activity(), RecognitionListener {
    private var recognizer: SpeechRecognizer? = null
    private var result: String? = null
    private lateinit var panel: LinearLayout
    private lateinit var message: TextView
    private var waitingSystem = false
    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    private val speech by lazy {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tr(R.string.speech_tag))
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        panel = stack().apply { pad(20); background = round(white, 26) }
        setContentView(panel)
        panel.put(Wave(this, true).apply { listen() }, full, dp(136))
        message = panel.put(label(tr(R.string.voice_preparing), 17, ink, 650).apply { gravity = Gravity.CENTER })
        panel.put(button(tr(R.string.cancel), mist, cool) { finish() }, top = 12)
        if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startLocal()
            else requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        } else fallback()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, granted: IntArray) {
        super.onRequestPermissionsResult(code, perms, granted)
        if (code == 1 && granted.firstOrNull() == PackageManager.PERMISSION_GRANTED) startLocal()
        else fallback()
    }

    private fun startLocal() {
        if (Build.VERSION.SDK_INT < 31) return fallback()
        runCatching {
            val local = SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            recognizer = local
            local.setRecognitionListener(this)
            local.startListening(speech)
        }.onFailure { fallback() }
        panel.postDelayed({ if (recognizer != null && !isFinishing) finish() }, 16_000)
    }

    private fun fallback() {
        release()
        if (panel.childCount > 3) return
        message.text = tr(R.string.voice_fallback)
        message.textSize = 14f
        panel.put(button(tr(R.string.voice_system)) {
            runCatching {
                waitingSystem = true
                startActivityForResult(speech, 8)
            }.onFailure {
                waitingSystem = false
                message.text = tr(R.string.voice_unavailable)
            }
        }, top = 8)
    }

    @Deprecated("Framework callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 8) {
            waitingSystem = false
            if (resultCode == RESULT_OK) accept(data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull())
            else finish()
        }
    }

    private fun accept(value: String?) {
        if (isFinishing || isDestroyed) return
        result = value?.trim()?.take(400)?.takeIf { it.isNotEmpty() }
        if (result != null) setResult(RESULT_OK, Intent().putExtra("words", result))
        finish()
    }

    private fun release() {
        val current = recognizer
        recognizer = null
        current?.cancel()
        current?.destroy()
    }

    override fun onStop() {
        release()
        if (!isFinishing && !waitingSystem && !isChangingConfigurations) finish()
        super.onStop()
    }

    override fun onDestroy() {
        release()
        val ticket = intent.getLongExtra("ticket", 0L)
        if (ticket != 0L && !isChangingConfigurations) GuideService.instance?.voiceResult(ticket, result)
        super.onDestroy()
    }

    override fun onReadyForSpeech(params: Bundle?) { message.text = tr(R.string.speak_now) }
    override fun onBeginningOfSpeech() { message.text = tr(R.string.listening) }
    override fun onEndOfSpeech() { message.text = tr(R.string.processing) }
    override fun onError(error: Int) { if (recognizer != null && !isFinishing) fallback() }
    override fun onResults(results: Bundle?) = accept(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
    override fun onPartialResults(partialResults: Bundle?) = Unit
    override fun onEvent(eventType: Int, params: Bundle?) = Unit
    override fun onRmsChanged(rmsdB: Float) = Unit
    override fun onBufferReceived(buffer: ByteArray?) = Unit
}
