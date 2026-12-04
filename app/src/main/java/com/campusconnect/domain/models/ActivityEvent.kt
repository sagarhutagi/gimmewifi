package com.campusconnect.domain.models

enum class ActivityEventType {
    WIFI_CONNECTED,
    WIFI_DISCONNECTED,
    REGISTERED_NETWORK_DETECTED,
    CAPTIVE_PORTAL_DETECTED,
    AUTHENTICATION_STARTED,
    AUTHENTICATION_SUCCESS,
    AUTHENTICATION_FAILED,
    ACCOUNT_SWITCHED,
    INTERNET_VERIFIED,
    SESSION_EXPIRED,
    RETRY_INITIATED,
    MANUAL_INTERVENTION_REQUIRED
}

enum class ActivityResult {
    INFO,
    SUCCESS,
    WARNING,
    FAILURE
}

data class ActivityEvent(
    val id: Long = 0L,
    val profileId: Long? = null,
    val eventType: ActivityEventType,
    val ssid: String? = null,
    val bssid: String? = null,
    val accountId: Long? = null,
    val accountDisplayName: String? = null,
    val result: ActivityResult,
    val title: String,
    val description: String,
    val metadata: Map<String, String> = emptyMap(),
    val timestamp: Long = System.currentTimeMillis()
)
