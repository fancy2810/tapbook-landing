package com.tapbook.app.localization

import android.content.Context
import java.util.Locale

data class DetectedRegion(
    val country: AppCountry,
    val language: AppLanguage
)

object RegionDetector {
    fun detect(context: Context): DetectedRegion {
        val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
        val country = AppCountry.fromCode(locale.country.ifBlank { "ET" }).let { found ->
            if (locale.country.isBlank()) AppCountry.ETHIOPIA else found
        }
        val language = if (locale.language.equals("am", true)) AppLanguage.AMHARIC else AppLanguage.ENGLISH
        return DetectedRegion(country, language)
    }
}
