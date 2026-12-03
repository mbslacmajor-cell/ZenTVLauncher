package com.zentv.launcher.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Langue de l'application (Système / Français / العربية / English), indépendante de la TV.
 * L'arabe utilise ar-TN : chiffres latins (usage tunisien) et mise en page RTL.
 */
object LocaleHelper {
    private const val PREFS = "locale_prefs"
    private const val KEY = "lang"

    val SUPPORTED = listOf("system", "fr", "ar", "en")

    fun getLanguage(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "system") ?: "system"

    fun setLanguage(context: Context, lang: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, lang).commit()
    }

    private fun localeFor(lang: String): Locale? = when (lang) {
        "fr" -> Locale.forLanguageTag("fr-TN")
        "ar" -> Locale.forLanguageTag("ar-TN")
        "en" -> Locale.forLanguageTag("en")
        else -> null
    }

    fun wrap(base: Context): Context {
        val locale = localeFor(getLanguage(base)) ?: return base
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
