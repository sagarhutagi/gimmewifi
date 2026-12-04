package com.campusconnect.data.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "portal_configurations")
data class PortalConfigurationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val portalUrl: String,
    val loginUrl: String? = null,
    val httpMethod: String,
    val usernameFieldIdentifier: String,
    val passwordFieldIdentifier: String,
    val submitButtonIdentifier: String? = null,
    val hiddenFieldsJson: String,
    val additionalParametersJson: String,
    val allowedRedirectHostsJson: String,
    val followRedirects: Boolean = true,
    val allowHttpCleartext: Boolean = false,
    val allowUntrustedCertForPortalHost: Boolean = false,
    val isUserApproved: Boolean = true,
    val successUrlPatternsJson: String,
    val successTextPatternsJson: String,
    val failureTextPatternsJson: String,
    val invalidCredentialsPatternsJson: String,
    val sessionActivePatternsJson: String,
    val timeoutSeconds: Int = 25,
    val connectivityCheckUrl: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)
