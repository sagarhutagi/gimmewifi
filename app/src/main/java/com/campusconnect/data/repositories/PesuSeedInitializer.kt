package com.campusconnect.data.repositories

import com.campusconnect.domain.models.PortalConfiguration
import com.campusconnect.domain.models.PortalHttpMethod
import com.campusconnect.domain.repositories.CollegeProfileRepository
import com.campusconnect.domain.repositories.PortalConfigurationRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PesuSeedInitializer @Inject constructor(
    private val profileRepository: CollegeProfileRepository,
    private val portalRepository: PortalConfigurationRepository
) {
    private val mutex = Mutex()

    suspend fun ensureInitialized() = mutex.withLock {
        if (profileRepository.getActiveProfile() != null) return@withLock

        val profileId = profileRepository.createProfile(
            name = PESU_PROFILE_NAME,
            autoLoginEnabled = true
        )

        portalRepository.saveForProfile(
            profileId = profileId,
            config = PortalConfiguration(
                name = "PESU Captive Portal",
                portalUrl = PESU_PORTAL_URL,
                loginUrl = PESU_PORTAL_URL,
                httpMethod = PortalHttpMethod.WEBVIEW_AUTO,
                usernameFieldIdentifier = "username",
                passwordFieldIdentifier = "password",
                submitButtonIdentifier = "#loginbutton",
                allowUntrustedCertForPortalHost = true,
                isUserApproved = true,
                followRedirects = true,
                timeoutSeconds = 25
            )
        )
    }

    companion object {
        const val PESU_PROFILE_NAME = "PES University"
        const val PESU_PORTAL_URL = "https://rr.pes.edu:8090/"
    }
}
