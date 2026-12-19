package dev.smartuse.android

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.*

class MainActivity : Activity() {
    private var live = true
    private var gateway: Gateway? = null
    private var disclosureAccepted = false
    private val rooms by lazy { listOf(tr(R.string.light), tr(R.string.music), tr(R.string.focus)) }
    private val states = BooleanArray(3)
    private var highlight = -1
    private lateinit var result: String
    private lateinit var controls: LinearLayout
    private lateinit var status: TextView
    private lateinit var input: EditText

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        result = tr(R.string.practice_instructions)
        live = savedInstanceState?.getBoolean("live") ?: true
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("live", live)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        GuideService.onChanged = { if (live) render() }
        if (live) render()
        if (GuideService.instance == null) GuideService.clearPending()
    }

    override fun onPause() {
        GuideService.onChanged = null
        super.onPause()
    }

    private fun render() {
        val page = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xffecf1ff.toInt(), mist, 0xfff9faff.toInt()))
            setOnApplyWindowInsetsListener { v, insets ->
                @Suppress("DEPRECATION")
                v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
                insets
            }
        }
        val content = stack().apply {
            pad(22, 20)
            isFocusableInTouchMode = true
            isFocusable = true
        }
        page.addView(content, full, wrap)
        setContentView(page)
        content.requestFocus()

        val header = content.put(stack(true))
        header.put(Wave(this), dp(34), dp(34))
        header.put(label(tr(R.string.app_name), 23, ink, 800).apply {
            maxLines = 1
            setAutoSizeTextTypeUniformWithConfiguration(14, 23, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
        }, 0, weight = 1f, left = 8)
        header.put(button(tr(R.string.language_button), white, blue) { chooseLanguage() }.apply {
            textSize = 13f
            pad(11, 7)
            minHeight = dp(40)
            contentDescription = tr(R.string.language_title)
        }, wrap, left = 4)
        header.put(label(if (GuideService.instance?.running == true) tr(R.string.session_running) else tr(R.string.session_idle),
            12, teal, 700).apply { pad(10, 7); background = round(0xffdcf8ef.toInt(), 20) }, wrap, left = 8)
        val tabs = content.put(stack(true).apply { pad(4); background = round(0xffdfe6f9.toInt(), 19) }, top = 22)
        for ((i, text) in listOf(tr(R.string.control_tab), tr(R.string.practice_tab)).withIndex()) {
            val selected = live == (i == 0)
            tabs.put(button(text, if (selected) white else 0, if (selected) blue else cool) {
                if (!selected) { live = !live; render() }
            }.apply { isSelected = selected; minHeight = dp(42) }, 0, weight = 1f)
        }
        if (live) livePage(content) else practice(content)
    }

    private fun chooseLanguage() {
        val labels = arrayOf(tr(R.string.language_system), tr(R.string.language_ko), tr(R.string.language_en))
        AlertDialog.Builder(this)
            .setTitle(R.string.language_title)
            .setSingleChoiceItems(labels, AppLanguage.selection(this)) { dialog, index ->
                dialog.dismiss()
                AppLanguage.applyChoice(this, index)
            }
            .setNegativeButton(R.string.cancel, null).show()
    }

    private fun practice(content: LinearLayout) {
        content.put(label(tr(R.string.practice_title), 27, ink, 800), wrap, top = 26)
        content.put(label(tr(R.string.practice_subtitle), 14, cool), wrap, top = 5)
        content.put(Wave(this, true).apply {
            contentDescription = tr(R.string.voice_start)
            isFocusable = true
            setOnClickListener { startActivityForResult(Intent(this@MainActivity, ListenActivity::class.java), 123) }
        }, full, dp(173), top = 3)
        input = field(tr(R.string.demo_tap_music))
        content.put(composer(input) { runPractice(input.text.toString().ifBlank { tr(R.string.demo_tap_music) }) })
        val examples = content.put(stack(true).apply { gravity = Gravity.CENTER }, top = 12)
        for ((i, value) in listOf(tr(R.string.demo_find_light), tr(R.string.demo_tap_music), tr(R.string.demo_tap_focus)).withIndex()) {
            examples.put(button(value, haze, blue) { runPractice(value) }.apply {
                textSize = 13f; pad(4, 9); minHeight = dp(42)
            }, 0, weight = 1f, left = if (i == 0) 0 else 6)
        }
        val room = content.put(stack().apply { pad(16); background = round(white, 24) }, top = 20)
        val title = room.put(stack(true))
        title.put(label(tr(R.string.practice_room), 17, ink, 700), 0, weight = 1f)
        title.put(label(tr(R.string.reset), 13, cool, 600).apply {
            pad(8, 6)
            action { states.fill(false); highlight = -1; result = tr(R.string.reset_done); renderRoom() }
        }, wrap)
        controls = room.put(stack(true), top = 12)
        status = room.put(label("", 14, cool).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }, top = 16)
        renderRoom()
        content.put(label(tr(R.string.practice_privacy), 12, cool), wrap, top = 14)
    }

    private fun renderRoom() {
        controls.removeAllViews()
        for ((i, text) in rooms.withIndex()) {
            val on = states[i]
            val cell = stack().apply {
                pad(3, 12)
                action(if (on) blue else mist, 16) { runPractice(tr(R.string.demo_tap_label, text)) }
                if (i == highlight) foreground = round(0, 16, if (on) mint else blue).apply {
                    setStroke(dp(2), if (on) mint else blue)
                }
                put(Symbol(this@MainActivity, i, on), dp(27), dp(27))
                put(label(text, 14, if (on) white else ink, 700), wrap, top = 6)
                put(label(if (on) tr(R.string.on_state) else tr(R.string.off_state), 11, if (on) white else cool), wrap, top = 1)
            }
            controls.put(cell, 0, weight = 1f, left = if (i == 0) 0 else 8)
        }
        status.text = result
    }

    private fun runPractice(command: String) {
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(input.windowToken, 0)
        input.clearFocus()
        input.setText("")
        result = try {
            val step = Commands.practice(command)
            highlight = step.item?.id ?: -1
            when (step.op) {
                Op.TAP -> {
                    states[highlight] = !states[highlight]
                    tr(if (states[highlight]) R.string.turned_on else R.string.turned_off, rooms[highlight])
                }
                Op.FIND -> tr(R.string.found_item, rooms[highlight])
                Op.STOP -> tr(R.string.practice_stopped)
                else -> tr(R.string.practice_external)
            }
        } catch (why: Refused) {
            highlight = -1
            description(why)
        }
        renderRoom()
        status.post { status.requestRectangleOnScreen(android.graphics.Rect(0, 0, status.width, status.height)) }
    }

    @Deprecated("Framework callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 123 && resultCode == RESULT_OK && !live) {
            data?.getStringExtra("words")?.let(::runPractice)
        }
    }

    private fun livePage(content: LinearLayout) {
        val service = GuideService.instance
        content.put(label(tr(R.string.live_title), 25, ink, 800), top = 28)
        content.put(label(tr(R.string.live_intro), 15, cool), top = 8)
        if (service?.running == true) {
            content.put(button(tr(R.string.end_session), red) { service.stop() }, top = 22)
            return
        }
        val info = content.put(stack().apply { pad(18); background = round(white, 24) }, top = 22)
        info.put(label(tr(R.string.screen_access), 18, ink, 750))
        info.put(label(tr(R.string.access_purpose), 14, cool), top = 10)
        info.put(label(tr(R.string.access_privacy), 14, cool), top = 10)
        info.put(button(if (service == null) tr(R.string.access_accept) else tr(R.string.app_accept)) {
            disclosureAccepted = true
            chooseApp()
        }, top = 18)
        info.put(button(tr(R.string.access_decline), mist, cool) {
            disclosureAccepted = false
            gateway = null
            live = false
            render()
        }, top = 8)
        content.put(button(if (gateway == null) tr(R.string.configure_ai) else tr(R.string.edit_ai), haze, blue) { configure() }, top = 16)
        content.put(label(tr(R.string.local_examples), 16, ink, 700), top = 22)
        content.put(label(tr(R.string.local_list), 15, cool), top = 7)
    }

    private fun chooseApp() {
        if (!disclosureAccepted) return
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val apps = packageManager.queryIntentActivities(query, 0)
            .filter { it.activityInfo.exported && it.activityInfo.packageName != packageName &&
                !Commands.forbidden(it.activityInfo.packageName) }
            .distinctBy { it.activityInfo.packageName }
            .map { it.loadLabel(packageManager).toString().take(50) to it.activityInfo }
            .sortedBy { it.first }
        if (apps.isEmpty()) return toast(tr(R.string.no_apps))
        val names = apps.map { "${it.first}\n${it.second.packageName}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle(tr(R.string.choose_app)).setItems(names) { _, i ->
            val (title, info) = apps[i]
            if (!disclosureAccepted) return@setItems
            val service = GuideService.instance
            runCatching {
                val component = ComponentName(info.packageName, info.name)
                if (service == null) {
                    GuideService.prepare(component, title, gateway)
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    toast(tr(R.string.access_manual))
                } else {
                    service.begin(component.packageName, title, gateway)
                    startActivity(Intent.makeMainActivity(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                gateway = null
            }.onFailure {
                GuideService.clearPending()
                service?.stop()
                toast(tr(if (service == null) R.string.access_manual else R.string.launch_failed))
            }
        }.setNegativeButton(tr(R.string.cancel), null).show()
    }

    private fun configure() {
        val form = stack().apply { pad(22, 12) }
        form.put(label(tr(R.string.ai_setup), 14, cool))
        val base = form.put(field(tr(R.string.ai_address)).apply { setText(gateway?.origin.orEmpty()) }, top = 12)
        val token = form.put(field(tr(R.string.ai_token), 1024).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }, top = 6)
        val dialog = AlertDialog.Builder(this).setTitle(tr(R.string.ai_connect))
            .setView(form).setNegativeButton(tr(R.string.cancel), null)
            .setNeutralButton(tr(R.string.clear)) { _, _ -> gateway = null; render() }
            .setPositiveButton(tr(R.string.apply_settings), null).create()
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            runCatching { Gateway.create(base.text.toString(), token.text.toString()) }.onSuccess {
                gateway = it; dialog.dismiss(); render()
            }.onFailure { toast(tr(R.string.bad_settings)) }
        }
    }

    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_SHORT).show()
}
