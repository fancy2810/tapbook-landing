package com.tapbook.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "detected_accounts",
    indices = [Index(value = ["channelId", "suffix"], unique = true)]
)
data class DetectedAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channelId: String,
    val suffix: String,
    val label: String,
    val lastSeenAt: Long,
    val manual: Boolean = false
)
