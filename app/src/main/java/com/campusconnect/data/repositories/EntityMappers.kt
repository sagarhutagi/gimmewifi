package com.campusconnect.data.repositories

import com.campusconnect.data.database.JsonSerialization
import com.campusconnect.data.entities.ActivityLogEntity
import com.campusconnect.data.entities.AuthenticationAccountEntity
import com.campusconnect.data.entities.CollegeProfileEntity
import com.campusconnect.data.entities.PortalConfigurationEntity
import com.campusconnect.data.entities.WifiNetworkEntity
import com.campusconnect.domain.models.ActivityEvent
import com.campusconnect.domain.models.ActivityEventType
import com.campusconnect.domain.models.ActivityResult
import com.campusconnect.domain.models.AuthenticationAccount
import com.campusconnect.domain.models.CollegeProfile
import com.campusconnect.domain.models.PortalConfiguration
import com.campusconnect.domain.models.PortalHttpMethod
import com.campusconnect.domain.models.WifiNetwork

internal fun CollegeProfileEntity.toDomain(): CollegeProfile = CollegeProfile(
    id = id,
    name = name,
    isEnabled = isEnabled,
    isActive = isActive,
    portalConfigId = portalConfigId,
    defaultAccountId = defaultAccountId,
    autoLoginEnabled = autoLoginEnabled,
    createdAt = createdAt,
    updatedAt = updatedAt
)

internal fun WifiNetworkEntity.toDomain(): WifiNetwork = WifiNetwork(
    id = id,
    profileId = profileId,
    ssid = ssid,
    isEnabled = isEnabled,
    lastBssid = lastBssid,
    lastConnectedAt = lastConnectedAt,
    createdAt = createdAt
)

internal fun PortalConfigurationEntity.toDomain(): PortalConfiguration = PortalConfiguration(
    id = id,
    name = name,
    portalUrl = portalUrl,
    loginUrl = loginUrl,
    httpMethod = runCatching { PortalHttpMethod.valueOf(httpMethod) }
        .getOrDefault(PortalHttpMethod.WEBVIEW_AUTO),
    usernameFieldIdentifier = usernameFieldIdentifier,
    passwordFieldIdentifier = passwordFieldIdentifier,
    submitButtonIdentifier = submitButtonIdentifier,
    hiddenFields = JsonSerialization.decodeStringMap(hiddenFieldsJson),
    additionalParameters = JsonSerialization.decodeStringMap(additionalParametersJson),
    allowedRedirectHosts = JsonSerialization.decodeStringList(allowedRedirectHostsJson),
    followRedirects = followRedirects,
    allowHttpCleartext = allowHttpCleartext,
    allowUntrustedCertForPortalHost = allowUntrustedCertForPortalHost,
    isUserApproved = isUserApproved,
    successUrlPatterns = JsonSerialization.decodeStringList(successUrlPatternsJson),
    successTextPatterns = JsonSerialization.decodeStringList(successTextPatternsJson),
    failureTextPatterns = JsonSerialization.decodeStringList(failureTextPatternsJson),
    invalidCredentialsPatterns = JsonSerialization.decodeStringList(invalidCredentialsPatternsJson),
    sessionActivePatterns = JsonSerialization.decodeStringList(sessionActivePatternsJson),
    timeoutSeconds = timeoutSeconds,
    connectivityCheckUrl = connectivityCheckUrl,
    createdAt = createdAt,
    updatedAt = updatedAt
)

internal fun PortalConfiguration.toEntity(nowMs: Long): PortalConfigurationEntity =
    PortalConfigurationEntity(
        id = id,
        name = name,
        portalUrl = portalUrl.trim(),
        loginUrl = loginUrl?.trim()?.takeIf { it.isNotEmpty() },
        httpMethod = httpMethod.name,
        usernameFieldIdentifier = usernameFieldIdentifier.trim().ifEmpty { "username" },
        passwordFieldIdentifier = passwordFieldIdentifier.trim().ifEmpty { "password" },
        submitButtonIdentifier = submitButtonIdentifier?.trim()?.takeIf { it.isNotEmpty() },
        hiddenFieldsJson = JsonSerialization.encodeStringMap(hiddenFields),
        additionalParametersJson = JsonSerialization.encodeStringMap(additionalParameters),
        allowedRedirectHostsJson = JsonSerialization.encodeStringList(allowedRedirectHosts),
        followRedirects = followRedirects,
        allowHttpCleartext = allowHttpCleartext,
        allowUntrustedCertForPortalHost = allowUntrustedCertForPortalHost,
        isUserApproved = isUserApproved,
        successUrlPatternsJson = JsonSerialization.encodeStringList(successUrlPatterns),
        successTextPatternsJson = JsonSerialization.encodeStringList(successTextPatterns),
        failureTextPatternsJson = JsonSerialization.encodeStringList(failureTextPatterns),
        invalidCredentialsPatternsJson = JsonSerialization.encodeStringList(invalidCredentialsPatterns),
        sessionActivePatternsJson = JsonSerialization.encodeStringList(sessionActivePatterns),
        timeoutSeconds = timeoutSeconds.coerceIn(5, 120),
        connectivityCheckUrl = connectivityCheckUrl?.trim()?.takeIf { it.isNotEmpty() },
        createdAt = if (id == 0L) nowMs else createdAt,
        updatedAt = nowMs
    )

internal fun AuthenticationAccountEntity.toDomain(): AuthenticationAccount = AuthenticationAccount(
    id = id,
    profileId = profileId,
    displayName = displayName,
    username = username,
    priority = priority,
    isEnabled = isEnabled,
    lastSuccessAt = lastSuccessAt,
    successCount = successCount,
    failureCount = failureCount,
    consecutiveFailures = consecutiveFailures,
    cooldownUntilMs = cooldownUntilMs,
    createdAt = createdAt,
    updatedAt = updatedAt
)

internal fun ActivityLogEntity.toDomain(): ActivityEvent = ActivityEvent(
    id = id,
    profileId = profileId,
    eventType = runCatching { ActivityEventType.valueOf(eventType) }
        .getOrDefault(ActivityEventType.WIFI_CONNECTED),
    ssid = ssid,
    bssid = bssid,
    accountId = accountId,
    accountDisplayName = accountDisplayName,
    result = runCatching { ActivityResult.valueOf(result) }
        .getOrDefault(ActivityResult.INFO),
    title = title,
    description = description,
    metadata = JsonSerialization.decodeStringMap(metadataJson),
    timestamp = timestamp
)
