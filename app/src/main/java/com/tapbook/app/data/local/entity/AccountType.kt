package com.tapbook.app.data.local.entity

/**
 * Chosen at Owner sign-up.
 * PERSONAL: individual ledger only — no join code, no cloud workspace, no Sales.
 * CORPORATE: Owner gets a shareable join code so Sales/Staff can see Live payments
 * (balances stay redacted on the Owner device; nothing extra is shared).
 */
enum class AccountType {
    PERSONAL,
    CORPORATE;

    companion object {
        fun from(raw: String?): AccountType =
            values().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CORPORATE
    }
}
