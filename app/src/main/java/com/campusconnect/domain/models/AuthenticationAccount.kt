package com.campusconnect.domain.models

data class AuthenticationAccount(
    val id: Long = 0L,
    val profileId: Long,
    val displayName: String,
    val username: String,
    val priority: Int = 0,
    val isEnabled: Boolean = true,
    val lastSuccessAt: Long? = null,
    val successCount: Int = 0,
    val failureCount: Int = 0,
    val consecutiveFailures: Int = 0,
    val cooldownUntilMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun isInCooldown(nowMs: Long): Boolean = cooldownUntilMs > nowMs
}
