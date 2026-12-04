package com.campusconnect.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "wifi_networks",
    foreignKeys = [
        ForeignKey(
            entity = CollegeProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["profileId"]),
        Index(value = ["profileId", "ssid"], unique = true)
    ]
)
data class WifiNetworkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val profileId: Long,
    val ssid: String,
    val isEnabled: Boolean = true,
    val lastBssid: String? = null,
    val lastConnectedAt: Long? = null,
    val createdAt: Long
)
