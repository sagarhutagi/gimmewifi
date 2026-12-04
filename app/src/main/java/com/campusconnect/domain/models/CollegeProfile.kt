package com.campusconnect.domain.models

data class CollegeProfile(
    val id: Long = 0L,
    val name: String,
    val isEnabled: Boolean = true,
    val isActive: Boolean = true,
    val portalConfigId: Long? = null,
    val defaultAccountId: Long? = null,
    val autoLoginEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
