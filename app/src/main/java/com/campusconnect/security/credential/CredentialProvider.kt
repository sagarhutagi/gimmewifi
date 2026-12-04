package com.campusconnect.security.credential

import com.campusconnect.security.encryption.CryptoEngine
import javax.inject.Inject
import javax.inject.Singleton

interface CredentialProvider {
    fun encryptPassword(rawPassword: String): String
    fun decryptPassword(encryptedPayload: String): String
    fun clearEncryptionKeys()
}

@Singleton
class SecureCredentialProvider @Inject constructor(
    private val cryptoEngine: CryptoEngine
) : CredentialProvider {
    override fun encryptPassword(rawPassword: String): String =
        cryptoEngine.encrypt(rawPassword)

    override fun decryptPassword(encryptedPayload: String): String =
        cryptoEngine.decrypt(encryptedPayload)

    override fun clearEncryptionKeys() {
        cryptoEngine.deleteKey()
    }
}
