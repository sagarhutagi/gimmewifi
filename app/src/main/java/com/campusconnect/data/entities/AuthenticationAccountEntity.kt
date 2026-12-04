package com.campusconnect.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "authentication_accounts",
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
        Index(value = ["profileId", "priority"])
    ]
)
data class AuthenticationAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val profileId: Long,
    val displayName: String,
    val username: String,
    val encryptedPasswordPayload: String,
    val priority: Int = 0,
    val isEnabled: Boolean = true,
    val lastSuccessAt: Long? = null,
    val successCount: Int = 0,
    val failureCount: Int = 0,
    val consecutiveFailures: Int = 0,
    val cooldownUntilMs: Long = 0L,
    val createdAt: Long,
    val updatedAt: Long
)
