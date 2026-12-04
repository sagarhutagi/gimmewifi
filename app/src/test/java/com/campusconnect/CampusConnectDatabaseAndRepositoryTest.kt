package com.campusconnect

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.robolectric.annotation.Config
import com.campusconnect.data.database.CampusConnectDatabase
import com.campusconnect.data.repositories.ActivityLogRepositoryImpl
import com.campusconnect.data.repositories.AuthenticationAccountRepositoryImpl
import com.campusconnect.data.repositories.CollegeProfileRepositoryImpl
import com.campusconnect.data.repositories.PortalConfigurationRepositoryImpl
import com.campusconnect.data.repositories.WifiNetworkRepositoryImpl
import com.campusconnect.domain.models.ActivityEvent
import com.campusconnect.domain.models.ActivityEventType
import com.campusconnect.domain.models.ActivityResult
import com.campusconnect.domain.models.PortalConfiguration
import com.campusconnect.security.credential.SecureCredentialProvider
import com.campusconnect.security.encryption.CryptoEngine
import com.campusconnect.utils.TimeProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CampusConnectDatabaseAndRepositoryTest {

    private lateinit var db: CampusConnectDatabase
    private val fakeTime = object : TimeProvider {
        override fun nowMs(): Long = 1_700_000_000_000L
    }

    /**
     * Deterministic reversible test CryptoEngine so Robolectric JVM tests verify
     * ciphertext storage without requiring hardware Keystore daemon.
     */
    private val testCryptoEngine = object : CryptoEngine {
        var keyDeleted = false
        override fun encrypt(plaintext: String): String = "ENC:${plaintext.reversed()}"
        override fun decrypt(payload: String): String = payload.removePrefix("ENC:").reversed()
        override fun deleteKey() { keyDeleted = true }
    }

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, CampusConnectDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `profile shares one portal config across multiple SSIDs and encrypts passwords`() = runTest {
        val profileRepo = CollegeProfileRepositoryImpl(db, db.collegeProfileDao(), fakeTime)
        val networkRepo = WifiNetworkRepositoryImpl(db.wifiNetworkDao(), fakeTime)
        val portalRepo = PortalConfigurationRepositoryImpl(db, db.portalConfigurationDao(), db.collegeProfileDao(), fakeTime)
        val credProvider = SecureCredentialProvider(testCryptoEngine)
        val accountRepo = AuthenticationAccountRepositoryImpl(
            db, db.authenticationAccountDao(), db.collegeProfileDao(), credProvider, fakeTime
        )

        val profileId = profileRepo.createProfile("Test University")
        networkRepo.addNetwork(profileId, "CAMPUS_WIFI")
        networkRepo.addNetwork(profileId, "CAMPUS_HOSTEL")

        val portalId = portalRepo.saveForProfile(
            profileId,
            PortalConfiguration(name = "Shared Portal", portalUrl = "https://portal.example.edu:8090/")
        )

        val accountId = accountRepo.addAccount(profileId, "Primary", "u1", "supersecret123")
        val rawEntity = db.authenticationAccountDao().getById(accountId)!!

        // Verify password is never stored in plaintext in Room
        assertNotEquals("supersecret123", rawEntity.encryptedPasswordPayload)
        assertFalse(rawEntity.encryptedPasswordPayload.contains("supersecret123"))
        assertEquals("supersecret123", accountRepo.decryptPassword(accountId))

        // Verify shared portal link and multi-SSID ownership
        val profile = profileRepo.getProfileById(profileId)!!
        assertEquals(portalId, profile.portalConfigId)
        assertEquals(2, networkRepo.getNetworksForProfile(profileId).size)

        // Wipe credentials clears DB and encryption key
        accountRepo.clearAllAccountsAndCredentials()
        assertTrue(accountRepo.getAccountsForProfile(profileId).isEmpty())
        assertTrue(testCryptoEngine.keyDeleted)
        assertNull(profileRepo.getProfileById(profileId)?.defaultAccountId)
    }

    @Test
    fun `activity log repository sanitizes sensitive parameters`() = runTest {
        val logRepo = ActivityLogRepositoryImpl(db.activityLogDao())
        logRepo.log(
            ActivityEvent(
                eventType = ActivityEventType.AUTHENTICATION_STARTED,
                result = ActivityResult.INFO,
                title = "Auth",
                description = "POST https://portal.edu/login?username=u1&password=mySecretPassword",
                metadata = mapOf("cookie" to "abc123", "portal" to "https://portal.edu")
            )
        )

        val saved = logRepo.getAll().first()
        assertFalse(saved.description.contains("mySecretPassword"))
        assertEquals("[REDACTED]", saved.metadata["cookie"])
    }
}
