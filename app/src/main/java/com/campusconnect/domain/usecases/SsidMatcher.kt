package com.campusconnect.domain.usecases

import com.campusconnect.domain.models.CollegeProfile
import com.campusconnect.domain.models.WifiNetwork
import com.campusconnect.utils.SsidNormalizer
import javax.inject.Inject
import javax.inject.Singleton

data class MatchedCampusNetwork(
    val profile: CollegeProfile,
    val network: WifiNetwork
)

@Singleton
class SsidMatcher @Inject constructor() {

    /**
     * Matches an observed Wi-Fi SSID against enabled college profiles and their enabled networks.
     * Prefers the active profile when multiple profiles register the same SSID.
     */
    fun findMatch(
        observedSsid: String?,
        profiles: List<CollegeProfile>,
        networks: List<WifiNetwork>
    ): MatchedCampusNetwork? {
        val normalizedSsid = SsidNormalizer.normalize(observedSsid) ?: return null
        val enabledProfiles = profiles
            .filter { it.isEnabled }
            .sortedByDescending { it.isActive }
            .associateBy { it.id }

        val enabledNetworks = networks.filter { it.isEnabled && it.profileId in enabledProfiles }

        // Prefer active profile match first
        for (profile in enabledProfiles.values) {
            val match = enabledNetworks.firstOrNull { network ->
                network.profileId == profile.id && SsidNormalizer.matches(network.ssid, normalizedSsid)
            }
            if (match != null) {
                return MatchedCampusNetwork(profile = profile, network = match)
            }
        }
        return null
    }
}
