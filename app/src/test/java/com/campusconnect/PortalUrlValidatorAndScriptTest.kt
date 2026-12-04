package com.campusconnect

import com.campusconnect.domain.models.PortalConfiguration
import com.campusconnect.network.authentication.PortalScriptGenerator
import com.campusconnect.network.authentication.PortalUrlValidator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortalUrlValidatorAndScriptTest {

    private val validator = PortalUrlValidator()
    private val scriptGenerator = PortalScriptGenerator()

    @Test
    fun `validator allows http and https redirects and blocks non-web schemes`() {
        val config = PortalConfiguration(
            name = "PESU Portal",
            portalUrl = "https://rr.pes.edu:8090/"
        )

        assertTrue(validator.isApprovedAndValidTarget("https://rr.pes.edu:8090/httpclient.html", config))
        assertTrue(validator.isApprovedAndValidTarget("https://pes.edu/welcome", config))
        assertTrue(validator.isApprovedAndValidTarget("http://172.16.0.1:8090/login", config))
        assertFalse(validator.isApprovedAndValidTarget("file:///etc/passwd", config))
        assertFalse(validator.isApprovedAndValidTarget("javascript:alert(1)", config))
    }

    @Test
    fun `script generator properly escapes quotes and includes selectors`() {
        val config = PortalConfiguration(
            name = "Portal",
            portalUrl = "https://rr.pes.edu:8090/",
            usernameFieldIdentifier = "username",
            passwordFieldIdentifier = "password",
            hiddenFields = mapOf("mode" to "191")
        )
        val script = scriptGenerator.buildFillAndSubmitScript(
            config = config,
            username = "user\"1",
            password = "p'a\\ss"
        )
        assertTrue(script.contains("\"user\\\"1\""))
        assertTrue(script.contains("\"mode\":\"191\""))
    }
}
