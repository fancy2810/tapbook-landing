package com.tapbook.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long? = null,
    val passengerCount: Int = 0,
    val totalAmount: Double = 0.0,
    val currency: String = "ETB",
    val isActive: Boolean = true
)
