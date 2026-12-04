package com.campusconnect.domain.models

data class WifiNetwork(
    val id: Long = 0L,
    val profileId: Long,
    val ssid: String,
    val isEnabled: Boolean = true,
    val lastBssid: String? = null,
    val lastConnectedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
