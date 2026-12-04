package com.campusconnect.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "activity_logs",
    foreignKeys = [
        ForeignKey(
            entity = CollegeProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["profileId"]),
        Index(value = ["timestamp"]),
        Index(value = ["eventType"])
    ]
)
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val profileId: Long? = null,
    val eventType: String,
    val ssid: String? = null,
    val bssid: String? = null,
    val accountId: Long? = null,
    val accountDisplayName: String? = null,
    val result: String,
    val title: String,
    val description: String,
    val metadataJson: String,
    val timestamp: Long
)
