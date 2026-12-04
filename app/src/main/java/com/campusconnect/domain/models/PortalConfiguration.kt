package com.campusconnect.domain.models

import kotlinx.serialization.Serializable

@Serializable
enum class PortalHttpMethod {
    WEBVIEW_AUTO,
    HTTP_POST,
    HTTP_GET
}

data class PortalConfiguration(
    val id: Long = 0L,
    val name: String,
    val portalUrl: String,
    val loginUrl: String? = null,
    val httpMethod: PortalHttpMethod = PortalHttpMethod.WEBVIEW_AUTO,
    val usernameFieldIdentifier: String = "username",
    val passwordFieldIdentifier: String = "password",
    val submitButtonIdentifier: String? = null,
    val hiddenFields: Map<String, String> = emptyMap(),
    val additionalParameters: Map<String, String> = emptyMap(),
    val allowedRedirectHosts: List<String> = emptyList(),
    val followRedirects: Boolean = true,
    val allowHttpCleartext: Boolean = false,
    val allowUntrustedCertForPortalHost: Boolean = false,
    val isUserApproved: Boolean = true,
    val successUrlPatterns: List<String> = DEFAULT_SUCCESS_URL_PATTERNS,
    val successTextPatterns: List<String> = DEFAULT_SUCCESS_TEXT_PATTERNS,
    val failureTextPatterns: List<String> = DEFAULT_FAILURE_TEXT_PATTERNS,
    val invalidCredentialsPatterns: List<String> = DEFAULT_INVALID_CREDENTIAL_PATTERNS,
    val sessionActivePatterns: List<String> = DEFAULT_SESSION_ACTIVE_PATTERNS,
    val timeoutSeconds: Int = 25,
    val connectivityCheckUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        val DEFAULT_SUCCESS_URL_PATTERNS = listOf("success", "logged_in", "welcome", "status")
        val DEFAULT_SUCCESS_TEXT_PATTERNS = listOf(
            "you are signed in",
            "signed in as",
            "login successful",
            "successfully logged in",
            "internet access granted"
        )
        val DEFAULT_FAILURE_TEXT_PATTERNS = listOf(
            "login failed",
            "authentication failed",
            "error occurred",
            "try again"
        )
        val DEFAULT_INVALID_CREDENTIAL_PATTERNS = listOf(
            "invalid username",
            "invalid user name",
            "invalid password",
            "wrong password",
            "incorrect username",
            "incorrect password",
            "invalid credentials",
            "authentication rejected",
            "maximum login limit",
            "could not log you on"
        )
        val DEFAULT_SESSION_ACTIVE_PATTERNS = listOf(
            "already logged in",
            "session already active",
            "already signed in"
        )
    }
}
