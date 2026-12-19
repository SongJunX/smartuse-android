package dev.smartuse.android

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/** System default, Korean, English. Android 13+ owns the per-app selection. */
internal object AppLanguage {
    private val tags = listOf("", "ko", "en")

    private fun prefs(context: Context) = context.getSharedPreferences("display", Context.MODE_PRIVATE)

    fun selection(context: Context): Int {
        val language = if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales
                .takeUnless { it.isEmpty }?.get(0)?.language
        } else {
            prefs(context).getString("language", "")
        }
        return tags.indexOf(language).coerceAtLeast(0)
    }

    fun applyChoice(activity: Activity, index: Int) {
        if (index == selection(activity)) return
        val tag = tags[index]
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            prefs(activity).edit().putString("language", tag).apply()
            activity.recreate()
        }
        // A pending approval must never silently change language.
        GuideService.instance?.takeIf { it.running }?.collapse()
    }

    /** Use a scoped configuration on older releases, including a service that was already bound. */
    fun wrap(base: Context): Context {
        val tag = tags[selection(base)]
        val locales = base.resources.configuration.locales
        if (tag.isEmpty() || (locales.size() == 1 && locales[0]?.language == tag)) return base
        val override = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
        return base.createConfigurationContext(override)
    }
}

internal fun Context.tr(id: Int, vararg values: Any): String {
    val localized = if (this is GuideService) AppLanguage.wrap(this) else this
    return if (values.isEmpty()) localized.getString(id) else localized.getString(id, *values)
}

internal fun Context.description(error: Refused) = tr(error.reason, *error.values)

internal fun Context.describe(step: Step): String = when (step.op) {
    Op.FIND -> tr(R.string.step_find, step.item!!.label)
    Op.TAP -> tr(R.string.step_tap, step.item!!.label)
    Op.TYPE -> tr(R.string.step_type, step.item!!.label, step.text)
    Op.DOWN -> tr(R.string.step_down)
    Op.UP -> tr(R.string.step_up)
    Op.BACK -> tr(R.string.step_back)
    Op.STOP -> tr(R.string.end_session)
}
