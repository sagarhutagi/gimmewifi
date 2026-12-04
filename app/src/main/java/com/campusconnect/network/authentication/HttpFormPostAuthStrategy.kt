package com.campusconnect.network.authentication

import com.campusconnect.di.IoDispatcher
import com.campusconnect.domain.models.AuthenticationResult
import com.campusconnect.domain.models.ConnectivityCheckResult
import com.campusconnect.domain.models.PortalConfiguration
import com.campusconnect.domain.models.PortalHttpMethod
import com.campusconnect.network.captiveportal.CaptivePortalDetector
import com.campusconnect.network.connectivity.ConnectivityVerifier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HttpFormPostAuthStrategy @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val urlValidator: PortalUrlValidator,
    private val connectivityVerifier: ConnectivityVerifier,
    private val captivePortalDetector: CaptivePortalDetector
) : PortalAuthenticationStrategy {

    override fun supports(method: PortalHttpMethod): Boolean =
        method == PortalHttpMethod.HTTP_POST || method == PortalHttpMethod.HTTP_GET

    override suspend fun authenticate(request: PortalAuthRequest): AuthenticationResult =
        withContext(ioDispatcher) {
            val config = request.configuration
            val targetUrl = config.loginUrl?.takeIf { it.isNotBlank() } ?: request.portalUrl
            if (!urlValidator.isApprovedAndValidTarget(targetUrl, config)) {
                return@withContext AuthenticationResult.UnsupportedPortal(
                    reason = "Portal URL is not approved or failed host validation",
                    portalUrl = targetUrl
                )
            }

            val timeoutMs = config.timeoutSeconds.coerceIn(5, 120) * 1000
            val formParams = buildMap {
                putAll(config.hiddenFields)
                putAll(config.additionalParameters)
                put(config.usernameFieldIdentifier, request.username)
                put(config.passwordFieldIdentifier, request.password)
            }
            val encodedBody = formParams.entries.joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
            }

            var connection: HttpURLConnection? = null
            try {
                val finalUrl = if (config.httpMethod == PortalHttpMethod.HTTP_GET) {
                    val sep = if ('?' in targetUrl) "&" else "?"
                    URL("$targetUrl$sep$encodedBody")
                } else {
                    URL(targetUrl)
                }

                connection = (if (request.network != null) {
                    request.network.openConnection(finalUrl)
                } else {
                    finalUrl.openConnection()
                }) as HttpURLConnection

                connection.apply {
                    connectTimeout = timeoutMs
                    readTimeout = timeoutMs
                    useCaches = false
                    instanceFollowRedirects = config.followRedirects
                    requestMethod = if (config.httpMethod == PortalHttpMethod.HTTP_GET) "GET" else "POST"
                    if (config.httpMethod == PortalHttpMethod.HTTP_POST) {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                        val bytes = encodedBody.toByteArray(Charsets.UTF_8)
                        outputStream.use { it.write(bytes) }
                    }
                }

                val code = connection.responseCode
                val body = runCatching {
                    val stream = if (code >= 400) connection.errorStream else connection.inputStream
                    stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
                val lowerBody = body.lowercase()

                val invalidMatch = config.invalidCredentialsPatterns.firstOrNull {
                    it.isNotBlank() && lowerBody.contains(it.lowercase())
                }
                if (invalidMatch != null) {
                    return@withContext AuthenticationResult.InvalidCredentials(
                        "Portal rejected credentials ($invalidMatch)"
                    )
                }

                val sessionMatch = config.sessionActivePatterns.firstOrNull {
                    it.isNotBlank() && lowerBody.contains(it.lowercase())
                }
                if (sessionMatch != null) {
                    return@withContext verifyAfterSubmission(request)
                }

                val failureMatch = config.failureTextPatterns.firstOrNull {
                    it.isNotBlank() && lowerBody.contains(it.lowercase())
                }
                if (failureMatch != null) {
                    return@withContext AuthenticationResult.UnknownError(
                        "Portal reported failure ($failureMatch)"
                    )
                }

                verifyAfterSubmission(request)
            } catch (e: UnknownHostException) {
                AuthenticationResult.NetworkError(
                    reason = "DNS resolution failed: ${e.message ?: "unknown host"}",
                    isDnsFailure = true
                )
            } catch (e: IOException) {
                AuthenticationResult.PortalUnavailable(
                    reason = e.message ?: "Failed to communicate with captive portal"
                )
            } catch (e: Exception) {
                AuthenticationResult.UnknownError(e.message ?: "HTTP authentication error")
            } finally {
                connection?.disconnect()
            }
        }

    private suspend fun verifyAfterSubmission(request: PortalAuthRequest): AuthenticationResult {
        val checkUrl = request.configuration.connectivityCheckUrl?.takeIf { it.isNotBlank() }
            ?: request.probeUrl
        return when (val verify = connectivityVerifier.verify(request.network, checkUrl)) {
            is ConnectivityCheckResult.Online -> {
                request.network?.let { captivePortalDetector.reportNetworkConnectivity(it, true) }
                AuthenticationResult.Success("Authenticated via HTTP form and internet verified")
            }
            is ConnectivityCheckResult.CaptivePortalDetected -> {
                AuthenticationResult.UnknownError("Portal form submitted, but internet access is still blocked")
            }
            is ConnectivityCheckResult.OfflineOrDnsFailure -> {
                AuthenticationResult.NetworkError(
                    reason = verify.reason,
                    isDnsFailure = verify.isDnsError
                )
            }
        }
    }
}
