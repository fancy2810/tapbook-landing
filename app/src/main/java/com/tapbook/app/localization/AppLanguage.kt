package com.tapbook.app.localization

data class AppLanguage(
    val code: String,
    val displayName: String
) {
    companion object {
        val ENGLISH = AppLanguage("en", "English")
        val AMHARIC = AppLanguage("am", "አማርኛ")
        val all = listOf(ENGLISH, AMHARIC)
        fun fromCode(code: String): AppLanguage = all.firstOrNull { it.code == code } ?: ENGLISH
    }
}
