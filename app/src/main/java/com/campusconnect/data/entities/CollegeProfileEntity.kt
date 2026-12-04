package com.campusconnect.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "college_profiles",
    foreignKeys = [
        ForeignKey(
            entity = PortalConfigurationEntity::class,
            parentColumns = ["id"],
            childColumns = ["portalConfigId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["portalConfigId"])]
)
data class CollegeProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val isEnabled: Boolean = true,
    val isActive: Boolean = true,
    val portalConfigId: Long? = null,
    val defaultAccountId: Long? = null,
    val autoLoginEnabled: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long
)
