package com.geode.launcher.utils

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import org.json.JSONObject
import java.util.Locale

/**
 * Loads launcher strings from assets/i18n/{en_US,ru_RU}.json and applies the
 * matching Android locale so existing stringResource() calls resolve correctly.
 */
object LocaleHelper {
    const val EN_US = "en_US"
    const val RU_RU = "ru_RU"

    private var cachedStrings: Map<String, String>? = null
    private var cachedTag: String? = null

    fun supportedTags(): List<String> = listOf(EN_US, RU_RU)

    fun languageLabel(context: Context, tag: String): String = when (tag) {
        RU_RU -> context.getString(com.geode.launcher.R.string.preference_language_russian)
        else -> context.getString(com.geode.launcher.R.string.preference_language_english)
    }

    fun currentTag(context: Context): String {
        val prefs = PreferenceUtils.get(context)
        val stored = prefs.getString(PreferenceUtils.Key.LANGUAGE)
        return when (stored) {
            RU_RU -> RU_RU
            EN_US -> EN_US
            else -> EN_US
        }
    }

    fun setLanguage(context: Context, tag: String) {
        val normalized = if (tag == RU_RU) RU_RU else EN_US
        PreferenceUtils.get(context).setString(PreferenceUtils.Key.LANGUAGE, normalized)
        cachedStrings = null
        cachedTag = null
    }

    fun wrap(context: Context): Context {
        val tag = currentTag(context)
        val locale = localeForTag(tag)
        return updateResources(context, locale)
    }

    fun applyToConfiguration(context: Context, config: Configuration): Configuration {
        val locale = localeForTag(currentTag(context))
        return Configuration(config).apply {
            setLocaleCompat(this, locale)
        }
    }

    /** Direct lookup from the JSON packs (optional; stringResource still works via locale). */
    fun t(context: Context, key: String, vararg formatArgs: Any?): String {
        val map = loadJson(context)
        val raw = map[key] ?: key
        return if (formatArgs.isNotEmpty()) {
            try {
                String.format(localeForTag(currentTag(context)), raw, *formatArgs)
            } catch (_: Exception) {
                raw
            }
        } else raw
    }

    private fun localeForTag(tag: String): Locale = when (tag) {
        RU_RU -> Locale("ru", "RU")
        else -> Locale("en", "US")
    }

    private fun updateResources(context: Context, locale: Locale): Context {
        Locale.setDefault(locale)
        val res = context.resources
        val config = Configuration(res.configuration)
        setLocaleCompat(config, locale)
        return context.createConfigurationContext(config)
    }

    private fun setLocaleCompat(config: Configuration, locale: Locale) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocales(LocaleList(locale))
        } else {
            @Suppress("DEPRECATION")
            config.locale = locale
        }
        config.setLayoutDirection(locale)
    }

    private fun loadJson(context: Context): Map<String, String> {
        val tag = currentTag(context)
        if (cachedStrings != null && cachedTag == tag) {
            return cachedStrings!!
        }
        val assetPath = "i18n/$tag.json"
        val map = try {
            context.assets.open(assetPath).bufferedReader().use { reader ->
                val obj = JSONObject(reader.readText())
                buildMap {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, obj.optString(k, k))
                    }
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
        cachedTag = tag
        cachedStrings = map
        return map
    }
}

/** Context wrapper that permanently applies the launcher language. */
class LocalizedContext(base: Context) : ContextWrapper(LocaleHelper.wrap(base))
