package com.campusconnect.network.connectivity

import android.net.Network
import com.campusconnect.di.IoDispatcher
import com.campusconnect.domain.models.ConnectivityCheckResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HttpConnectivityVerifier @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : ConnectivityVerifier {

    override suspend fun verify(
        network: Network?,
        probeUrl: String,
        timeoutMs: Int
    ): ConnectivityCheckResult = withContext(ioDispatcher) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(probeUrl)
            connection = (if (network != null) {
                network.openConnection(url)
            } else {
                url.openConnection()
            }) as HttpURLConnection

            connection.apply {
                instanceFollowRedirects = false
                useCaches = false
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
                setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                setRequestProperty("Pragma", "no-cache")
            }

            val code = connection.responseCode
            val location = connection.getHeaderField("Location")

            when {
                code == HttpURLConnection.HTTP_NO_CONTENT -> ConnectivityCheckResult.Online
                code in listOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                ) -> ConnectivityCheckResult.CaptivePortalDetected(redirectLocation = location)
                code == 511 -> ConnectivityCheckResult.CaptivePortalDetected(redirectLocation = location)
                code == HttpURLConnection.HTTP_OK -> {
                    // A 204 probe endpoint returning 200 OK indicates captive portal interception
                    if (probeUrl.contains("204")) {
                        ConnectivityCheckResult.CaptivePortalDetected(redirectLocation = location)
                    } else {
                        ConnectivityCheckResult.Online
                    }
                }
                else -> ConnectivityCheckResult.OfflineOrDnsFailure(
                    reason = "Unexpected HTTP status $code from connectivity probe",
                    isDnsError = false
                )
            }
        } catch (e: UnknownHostException) {
            ConnectivityCheckResult.OfflineOrDnsFailure(
                reason = "DNS resolution failed: ${e.message ?: "unknown host"}",
                isDnsError = true
            )
        } catch (e: IOException) {
            ConnectivityCheckResult.OfflineOrDnsFailure(
                reason = e.message ?: "Network I/O error",
                isDnsError = false
            )
        } catch (e: Exception) {
            ConnectivityCheckResult.OfflineOrDnsFailure(
                reason = e.message ?: "Connectivity check error",
                isDnsError = false
            )
        } finally {
            connection?.disconnect()
        }
    }
}
