package com.campusconnect.utils

object SsidNormalizer {
    private const val UNKNOWN_SSID_TOKEN = "<unknown ssid>"

    /**
     * Strips surrounding quotes returned by WifiInfo.ssid on Android and rejects
     * redacted/empty placeholders.
     */
    fun normalize(rawSsid: String?): String? {
        if (rawSsid.isNullOrBlank()) return null
        val trimmed = rawSsid.trim()
        val unquoted = if (trimmed.length >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            trimmed.substring(1, trimmed.length - 1)
        } else {
            trimmed
        }
        if (unquoted.isBlank() || unquoted.equals(UNKNOWN_SSID_TOKEN, ignoreCase = true) || unquoted == "0x") {
            return null
        }
        return unquoted
    }

    fun matches(configuredSsid: String, observedSsid: String?): Boolean {
        val normalizedObserved = normalize(observedSsid) ?: return false
        val normalizedConfigured = normalize(configuredSsid) ?: return false
        return normalizedConfigured == normalizedObserved
    }
}
