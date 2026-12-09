package com.tapbook.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Manual notebook rows — separate from SMS/notification payment ledger. */
enum class NotebookEntryKind {
    CREDIT,
    DEBT,
    CASH;

    companion object {
        fun fromId(raw: String?): NotebookEntryKind =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CASH
    }
}

@Entity(tableName = "notebook_entries")
data class NotebookEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val kind: String = NotebookEntryKind.CASH.name,
    val partyName: String = "",
    val productType: String = "",
    val quantity: Double = 0.0,
    val amount: Double = 0.0,
    val currency: String = "ETB",
    val note: String = ""
) {
    val entryKind: NotebookEntryKind get() = NotebookEntryKind.fromId(kind)
}
