package com.tapbook.app.localization

data class AppCountry(
    val code: String,
    val displayName: String,
    val defaultCurrency: String,
    val isEthiopia: Boolean
) {
    companion object {
        val ETHIOPIA = AppCountry("ET", "Ethiopia", "ETB", true)
        val UNITED_STATES = AppCountry("US", "United States", "USD", false)
        val UNITED_KINGDOM = AppCountry("GB", "United Kingdom", "GBP", false)
        val KENYA = AppCountry("KE", "Kenya", "KES", false)
        val all = listOf(ETHIOPIA, UNITED_STATES, UNITED_KINGDOM, KENYA)
        fun fromCode(code: String): AppCountry = all.firstOrNull { it.code.equals(code, true) } ?: ETHIOPIA
    }
}
