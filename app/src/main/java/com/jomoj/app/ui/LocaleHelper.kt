package com.jomoj.app.ui

import android.content.Context
import android.content.res.Configuration
import com.jomoj.app.data.SettingsStore
import java.util.Locale

object LocaleHelper {
    fun wrap(base: Context): Context {
        val lang = SettingsStore.languageSync(base)
        if (lang == "system") return base
        val locale = Locale.forLanguageTag(lang)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}
