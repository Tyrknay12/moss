package dev.tyrknay.moss

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import dev.tyrknay.moss.core.model.AppLanguage
import java.util.Locale

/** Overrides the UI locale without recreating the activity. */
fun Context.withLanguage(language: AppLanguage): Context {
    if (language == AppLanguage.SYSTEM) return this
    val locale = Locale.forLanguageTag(language.tag)
    val configuration = Configuration(resources.configuration)
    configuration.setLocale(locale)
    val localized = createConfigurationContext(configuration)
    // Keep the original context as the base so startActivity() still reaches the Activity.
    return object : ContextWrapper(this) {
        override fun getResources() = localized.resources
        override fun getAssets() = localized.assets
    }
}
