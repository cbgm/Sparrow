package com.cbgm.sparrow.core.ui.locale

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.staticCompositionLocalOf
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

/**
 * The app language on iOS. iOS reads an app's language from its "AppleLanguages" setting, so a chosen language is
 * stored there (and removed for the system language); Compose resources follow the provided value at once.
 */
actual object LocalAppLocale {
    private const val APPLE_LANGUAGES_KEY = "AppleLanguages"
    private val systemLanguage: String = NSLocale.preferredLanguages.firstOrNull() as? String ?: "en"
    private val localAppLocale = staticCompositionLocalOf { systemLanguage }

    actual val current: String
        @Composable get() = localAppLocale.current

    @Composable
    actual infix fun provides(
        value: String?
    ): ProvidedValue<*> {
        val userDefaults = NSUserDefaults.standardUserDefaults
        if (value == null) {
            userDefaults.removeObjectForKey(APPLE_LANGUAGES_KEY)
        } else {
            userDefaults.setObject(listOf(value), forKey = APPLE_LANGUAGES_KEY)
        }
        return localAppLocale.provides(value ?: systemLanguage)
    }
}
