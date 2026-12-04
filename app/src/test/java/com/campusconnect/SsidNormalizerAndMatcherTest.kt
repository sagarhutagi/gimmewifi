package com.campusconnect

import com.campusconnect.domain.models.CollegeProfile
import com.campusconnect.domain.models.WifiNetwork
import com.campusconnect.domain.usecases.SsidMatcher
import com.campusconnect.utils.SsidNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SsidNormalizerAndMatcherTest {

    private val matcher = SsidMatcher()

    @Test
    fun `normalize strips quotes and rejects redacted values`() {
        assertEquals("CAMPUS_WIFI", SsidNormalizer.normalize("\"CAMPUS_WIFI\""))
        assertEquals("CAMPUS_HOSTEL", SsidNormalizer.normalize("CAMPUS_HOSTEL"))
        assertNull(SsidNormalizer.normalize("<unknown ssid>"))
        assertNull(SsidNormalizer.normalize("\"<unknown ssid>\""))
        assertNull(SsidNormalizer.normalize("0x"))
        assertNull(SsidNormalizer.normalize("   "))
        assertNull(SsidNormalizer.normalize(null))
    }

    @Test
    fun `matcher resolves multiple SSIDs to single shared college profile`() {
        val profile = CollegeProfile(id = 1L, name = "University", isEnabled = true, isActive = true)
        val networks = listOf(
            WifiNetwork(id = 10L, profileId = 1L, ssid = "CAMPUS_MAIN", isEnabled = true),
            WifiNetwork(id = 11L, profileId = 1L, ssid = "CAMPUS_HOSTEL", isEnabled = true),
            WifiNetwork(id = 12L, profileId = 1L, ssid = "CAMPUS_DISABLED", isEnabled = false)
        )

        val matchMain = matcher.findMatch("\"CAMPUS_MAIN\"", listOf(profile), networks)
        val matchHostel = matcher.findMatch("CAMPUS_HOSTEL", listOf(profile), networks)
        val matchDisabled = matcher.findMatch("CAMPUS_DISABLED", listOf(profile), networks)

        assertEquals(1L, matchMain?.profile?.id)
        assertEquals(10L, matchMain?.network?.id)
        assertEquals(1L, matchHostel?.profile?.id)
        assertEquals(11L, matchHostel?.network?.id)
        assertNull(matchDisabled)
    }

    @Test
    fun `matcher ignores disabled profile`() {
        val disabledProfile = CollegeProfile(id = 1L, name = "University", isEnabled = false, isActive = true)
        val networks = listOf(WifiNetwork(id = 10L, profileId = 1L, ssid = "CAMPUS_MAIN", isEnabled = true))

        assertNull(matcher.findMatch("CAMPUS_MAIN", listOf(disabledProfile), networks))
    }
}
