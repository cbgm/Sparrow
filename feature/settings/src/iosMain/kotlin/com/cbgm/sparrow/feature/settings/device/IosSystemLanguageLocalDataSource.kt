package com.cbgm.sparrow.feature.settings.device

import platform.Foundation.NSGlobalDomain
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

/**
 * The phone language. Sparrow's own language choice is stored in the app's AppleLanguages setting (LocalAppLocale), which
 * also changes NSLocale.preferredLanguages for the app, so the phone's setting is read from the global domain first.
 */
class IosSystemLanguageLocalDataSource : SystemLanguageLocalDataSource {
    override fun getLanguageTag(): String {
        val global = NSUserDefaults.standardUserDefaults.persistentDomainForName(NSGlobalDomain)
        val phoneLanguages = global?.get(APPLE_LANGUAGES_KEY) as? List<*>
        return phoneLanguages?.firstOrNull() as? String
            ?: NSLocale.preferredLanguages.firstOrNull() as? String
            ?: DEFAULT_LANGUAGE
    }

    private companion object {
        const val APPLE_LANGUAGES_KEY = "AppleLanguages"
        const val DEFAULT_LANGUAGE = "en"
    }
}
