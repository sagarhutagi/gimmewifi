package com.campusconnect.data.repositories

import androidx.room.withTransaction
import com.campusconnect.data.dao.AuthenticationAccountDao
import com.campusconnect.data.dao.CollegeProfileDao
import com.campusconnect.data.database.CampusConnectDatabase
import com.campusconnect.data.entities.AuthenticationAccountEntity
import com.campusconnect.domain.models.AuthenticationAccount
import com.campusconnect.domain.repositories.AuthenticationAccountRepository
import com.campusconnect.security.credential.CredentialProvider
import com.campusconnect.utils.TimeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthenticationAccountRepositoryImpl @Inject constructor(
    private val database: CampusConnectDatabase,
    private val accountDao: AuthenticationAccountDao,
    private val profileDao: CollegeProfileDao,
    private val credentialProvider: CredentialProvider,
    private val timeProvider: TimeProvider
) : AuthenticationAccountRepository {

    override fun observeAccountsForProfile(profileId: Long): Flow<List<AuthenticationAccount>> =
        accountDao.observeByProfile(profileId).map { list -> list.map { it.toDomain() } }

    override suspend fun getAccountsForProfile(profileId: Long): List<AuthenticationAccount> =
        accountDao.getByProfile(profileId).map { it.toDomain() }

    override suspend fun getAccountById(accountId: Long): AuthenticationAccount? =
        accountDao.getById(accountId)?.toDomain()

    override suspend fun addAccount(
        profileId: Long,
        displayName: String,
        username: String,
        rawPassword: String,
        priority: Int
    ): Long {
        val now = timeProvider.nowMs()
        val trimmedUser = username.trim()
        require(trimmedUser.isNotEmpty()) { "Username cannot be blank" }
        require(rawPassword.isNotEmpty()) { "Password cannot be empty" }
        val encrypted = credentialProvider.encryptPassword(rawPassword)
        val label = displayName.trim().ifEmpty { trimmedUser }

        return database.withTransaction {
            val existing = accountDao.getByProfile(profileId)
            val resolvedPriority = if (priority > 0) priority else (existing.maxOfOrNull { it.priority } ?: 0) + 1
            val id = accountDao.insert(
                AuthenticationAccountEntity(
                    profileId = profileId,
                    displayName = label,
                    username = trimmedUser,
                    encryptedPasswordPayload = encrypted,
                    priority = resolvedPriority,
                    isEnabled = true,
                    createdAt = now,
                    updatedAt = now
                )
            )
            val profile = profileDao.getById(profileId)
            if (profile != null && profile.defaultAccountId == null) {
                profileDao.setDefaultAccount(profileId, id, now)
            }
            id
        }
    }

    override suspend fun updateAccount(
        accountId: Long,
        displayName: String,
        username: String,
        newRawPassword: String?,
        priority: Int
    ) {
        val existing = accountDao.getById(accountId) ?: return
        val trimmedUser = username.trim()
        require(trimmedUser.isNotEmpty()) { "Username cannot be blank" }
        val encrypted = if (!newRawPassword.isNullOrEmpty()) {
            credentialProvider.encryptPassword(newRawPassword)
        } else {
            existing.encryptedPasswordPayload
        }
        accountDao.update(
            existing.copy(
                displayName = displayName.trim().ifEmpty { trimmedUser },
                username = trimmedUser,
                encryptedPasswordPayload = encrypted,
                priority = priority,
                updatedAt = timeProvider.nowMs()
            )
        )
    }

    override suspend fun setAccountEnabled(accountId: Long, enabled: Boolean) {
        accountDao.setEnabled(accountId, enabled, timeProvider.nowMs())
    }

    override suspend fun updateAccountPriority(accountId: Long, priority: Int) {
        accountDao.updatePriority(accountId, priority, timeProvider.nowMs())
    }

    override suspend fun swapPriorities(firstAccountId: Long, secondAccountId: Long) {
        val now = timeProvider.nowMs()
        database.withTransaction {
            val first = accountDao.getById(firstAccountId) ?: return@withTransaction
            val second = accountDao.getById(secondAccountId) ?: return@withTransaction
            accountDao.updatePriority(first.id, second.priority, now)
            accountDao.updatePriority(second.id, first.priority, now)
        }
    }

    override suspend fun deleteAccount(accountId: Long) {
        database.withTransaction {
            val target = accountDao.getById(accountId) ?: return@withTransaction
            accountDao.deleteById(accountId)
            val profile = profileDao.getById(target.profileId)
            if (profile?.defaultAccountId == accountId) {
                val nextDefault = accountDao.getByProfile(target.profileId).firstOrNull()?.id
                profileDao.setDefaultAccount(target.profileId, nextDefault, timeProvider.nowMs())
            }
        }
    }

    override suspend fun clearAllAccountsAndCredentials() {
        database.withTransaction {
            accountDao.deleteAll()
            profileDao.getAll().forEach { profile ->
                if (profile.defaultAccountId != null) {
                    profileDao.setDefaultAccount(profile.id, null, timeProvider.nowMs())
                }
            }
        }
        credentialProvider.clearEncryptionKeys()
    }

    override suspend fun recordSuccess(accountId: Long, timestampMs: Long) {
        accountDao.recordSuccess(accountId, timestampMs)
    }

    override suspend fun recordFailure(accountId: Long, cooldownUntilMs: Long, timestampMs: Long) {
        accountDao.recordFailure(accountId, cooldownUntilMs, timestampMs)
    }

    override suspend fun decryptPassword(accountId: Long): String? {
        val entity = accountDao.getById(accountId) ?: return null
        return credentialProvider.decryptPassword(entity.encryptedPasswordPayload)
    }
}
