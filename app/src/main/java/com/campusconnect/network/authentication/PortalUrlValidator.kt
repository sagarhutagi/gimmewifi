package com.campusconnect.network.authentication

import com.campusconnect.domain.models.PortalConfiguration
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PortalUrlValidator @Inject constructor() {

    fun isApprovedAndValidTarget(url: String, config: PortalConfiguration): Boolean {
        val uri = parseUri(url) ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        return scheme == "https" || scheme == "http"
    }

    private fun parseUri(raw: String): URI? = runCatching { URI(raw.trim()) }.getOrNull()
}
