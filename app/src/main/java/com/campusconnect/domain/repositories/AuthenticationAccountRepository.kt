package com.campusconnect.domain.repositories

import com.campusconnect.domain.models.AuthenticationAccount
import kotlinx.coroutines.flow.Flow

interface AuthenticationAccountRepository {
    fun observeAccountsForProfile(profileId: Long): Flow<List<AuthenticationAccount>>
    suspend fun getAccountsForProfile(profileId: Long): List<AuthenticationAccount>
    suspend fun getAccountById(accountId: Long): AuthenticationAccount?
    suspend fun addAccount(
        profileId: Long,
        displayName: String,
        username: String,
        rawPassword: String,
        priority: Int = 0
    ): Long
    suspend fun updateAccount(
        accountId: Long,
        displayName: String,
        username: String,
        newRawPassword: String?,
        priority: Int
    )
    suspend fun setAccountEnabled(accountId: Long, enabled: Boolean)
    suspend fun updateAccountPriority(accountId: Long, priority: Int)
    suspend fun swapPriorities(firstAccountId: Long, secondAccountId: Long)
    suspend fun deleteAccount(accountId: Long)
    suspend fun clearAllAccountsAndCredentials()
    suspend fun recordSuccess(accountId: Long, timestampMs: Long)
    suspend fun recordFailure(accountId: Long, cooldownUntilMs: Long, timestampMs: Long)
    suspend fun decryptPassword(accountId: Long): String?
}
