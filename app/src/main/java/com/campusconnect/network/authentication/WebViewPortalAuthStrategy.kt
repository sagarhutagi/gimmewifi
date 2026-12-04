package com.campusconnect.network.authentication

import android.annotation.SuppressLint
import android.content.Context
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.campusconnect.di.MainDispatcher
import com.campusconnect.domain.models.AuthenticationResult
import com.campusconnect.domain.models.ConnectivityCheckResult
import com.campusconnect.domain.models.PortalHttpMethod
import com.campusconnect.network.captiveportal.CaptivePortalDetector
import com.campusconnect.network.connectivity.ConnectivityVerifier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class WebViewPortalAuthStrategy @Inject constructor(
    @ApplicationContext private val context: Context,
    @MainDispatcher private val mainDispatcher: CoroutineDispatcher,
    private val urlValidator: PortalUrlValidator,
    private val scriptGenerator: PortalScriptGenerator,
    private val captivePortalDetector: CaptivePortalDetector,
    private val connectivityVerifier: ConnectivityVerifier
) : PortalAuthenticationStrategy {

    override fun supports(method: PortalHttpMethod): Boolean =
        method == PortalHttpMethod.WEBVIEW_AUTO

    override suspend fun authenticate(request: PortalAuthRequest): AuthenticationResult {
        val config = request.configuration
        if (!urlValidator.isApprovedAndValidTarget(request.portalUrl, config)) {
            return AuthenticationResult.UnsupportedPortal(
                reason = "Portal URL is not approved or failed host/scheme validation",
                portalUrl = request.portalUrl
            )
        }

        val timeoutMs = config.timeoutSeconds.coerceIn(5, 120) * 1000L
        var boundToWifi = false
        if (request.network != null) {
            boundToWifi = captivePortalDetector.bindProcessToNetwork(request.network)
        }

        return try {
            val webOutcome = withTimeoutOrNull(timeoutMs) {
                executeWebViewFlow(request)
            } ?: AuthenticationResult.Timeout("Portal authentication timed out after ${config.timeoutSeconds}s")

            when (webOutcome) {
                is AuthenticationResult.Success,
                is AuthenticationResult.SessionAlreadyActive -> {
                    request.network?.let { captivePortalDetector.reportNetworkConnectivity(it, true) }
                    AuthenticationResult.Success("Signed in to ${request.configuration.name}")
                }
                else -> webOutcome
            }
        } finally {
            if (boundToWifi) {
                captivePortalDetector.bindProcessToNetwork(null)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun logout(network: android.net.Network?, portalUrl: String) {
        var boundToWifi = false
        if (network != null) {
            boundToWifi = captivePortalDetector.bindProcessToNetwork(network)
        }
        try {
            withTimeoutOrNull(10_000L) {
                withContext(mainDispatcher) {
                    suspendCancellableCoroutine<Unit> { continuation ->
                        var webView: WebView? = null
                        var clickedLogout = false
                        var completed = false

                        fun finish() {
                            if (completed) return
                            completed = true
                            webView?.apply {
                                stopLoading()
                                loadUrl("about:blank")
                                destroy()
                            }
                            webView = null
                            if (continuation.isActive) {
                                continuation.resume(Unit)
                            }
                        }

                        try {
                            val view = WebView(context).apply {
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    @Suppress("DEPRECATION")
                                    allowFileAccessFromFileURLs = false
                                    @Suppress("DEPRECATION")
                                    allowUniversalAccessFromFileURLs = false
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                }
                            }
                            webView = view
                            view.webViewClient = object : WebViewClient() {
                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?
                                ) {
                                    handler?.proceed()
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (completed || view == null || url == null || url == "about:blank") return
                                    if (!clickedLogout) {
                                        clickedLogout = true
                                        val logoutJs = """
                                            (function() {
                                                var btn = document.getElementById('loginbutton')
                                                    || document.querySelector('input[type="submit"], button[type="submit"], button');
                                                if (btn) {
                                                    btn.click();
                                                    return 'CLICKED';
                                                }
                                                return 'NO_BTN';
                                            })();
                                        """.trimIndent()
                                        view.evaluateJavascript(logoutJs) {
                                            CoroutineScope(mainDispatcher).launch {
                                                delay(1_500L)
                                                finish()
                                            }
                                        }
                                    } else {
                                        finish()
                                    }
                                }
                            }
                            continuation.invokeOnCancellation {
                                view.post { finish() }
                            }
                            view.loadUrl(portalUrl)
                        } catch (_: Exception) {
                            finish()
                        }
                    }
                }
            }
        } finally {
            if (boundToWifi) {
                captivePortalDetector.bindProcessToNetwork(null)
            }
        }
    }

    private suspend fun verifyPostLoginConnectivity(
        request: PortalAuthRequest,
        initialOutcome: AuthenticationResult
    ): AuthenticationResult {
        val checkUrl = request.configuration.connectivityCheckUrl?.takeIf { it.isNotBlank() }
            ?: request.probeUrl
        return when (val verifyResult = connectivityVerifier.verify(request.network, checkUrl)) {
            is ConnectivityCheckResult.Online -> {
                request.network?.let { captivePortalDetector.reportNetworkConnectivity(it, true) }
                AuthenticationResult.Success("Authenticated and verified internet connectivity")
            }
            is ConnectivityCheckResult.CaptivePortalDetected -> {
                if (initialOutcome is AuthenticationResult.SessionAlreadyActive) {
                    AuthenticationResult.UnsupportedPortal(
                        reason = "Portal reports active session, but internet is still intercepted",
                        portalUrl = request.portalUrl
                    )
                } else {
                    AuthenticationResult.UnknownError("Form submitted, but captive portal still intercepts traffic")
                }
            }
            is ConnectivityCheckResult.OfflineOrDnsFailure -> {
                AuthenticationResult.NetworkError(
                    reason = verifyResult.reason,
                    isDnsFailure = verifyResult.isDnsError
                )
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun executeWebViewFlow(request: PortalAuthRequest): AuthenticationResult =
        withContext(mainDispatcher) {
            suspendCancellableCoroutine { continuation ->
                val config = request.configuration
                var webView: WebView? = null
                var hasSubmitted = false
                var completed = false

                fun finish(result: AuthenticationResult) {
                    if (completed) return
                    completed = true
                    webView?.apply {
                        stopLoading()
                        loadUrl("about:blank")
                        clearHistory()
                        destroy()
                    }
                    webView = null
                    if (continuation.isActive) {
                        continuation.resume(result)
                    }
                }

                try {
                    val view = WebView(context).apply {
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            @Suppress("DEPRECATION")
                            allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            allowUniversalAccessFromFileURLs = false
                            setSupportMultipleWindows(false)
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            loadsImagesAutomatically = false
                        }
                    }
                    webView = view

                    view.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            webRequest: WebResourceRequest?
                        ): Boolean {
                            val target = webRequest?.url?.toString() ?: return true
                            return !urlValidator.isApprovedAndValidTarget(target, config)
                        }

                        override fun onReceivedSslError(
                            view: WebView?,
                            handler: SslErrorHandler?,
                            error: SslError?
                        ) {
                            handler?.proceed()
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            webRequest: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (webRequest?.isForMainFrame == true) {
                                finish(
                                    AuthenticationResult.PortalUnavailable(
                                        error?.description?.toString() ?: "Portal page failed to load"
                                    )
                                )
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (completed || view == null || url == null || url == "about:blank") return

                            val inspectScript = scriptGenerator.buildInspectOutcomeScript(config)
                            view.evaluateJavascript(inspectScript) { rawOutcome ->
                                if (completed) return@evaluateJavascript
                                val outcomeJson = parseJsonString(rawOutcome)
                                val outcome = outcomeJson?.optString("outcome").orEmpty()
                                val match = outcomeJson?.optString("match").orEmpty()

                                when (outcome) {
                                    "INVALID_CREDENTIALS" -> {
                                        if (hasSubmitted) {
                                            finish(AuthenticationResult.InvalidCredentials("Portal rejected credentials ($match)"))
                                            return@evaluateJavascript
                                        }
                                    }
                                    "SESSION_ACTIVE" -> {
                                        finish(AuthenticationResult.SessionAlreadyActive("Portal indicates active session ($match)"))
                                        return@evaluateJavascript
                                    }
                                    "LIKELY_SUCCESS" -> {
                                        finish(AuthenticationResult.Success("Portal reported success ($match)"))
                                        return@evaluateJavascript
                                    }
                                    "FAILURE_TEXT" -> {
                                        if (hasSubmitted) {
                                            finish(AuthenticationResult.UnknownError("Portal reported failure ($match)"))
                                            return@evaluateJavascript
                                        }
                                    }
                                    "UNKNOWN" -> {
                                        if (hasSubmitted) {
                                            finish(AuthenticationResult.Success("Portal redirected after login"))
                                            return@evaluateJavascript
                                        }
                                    }
                                }

                                if (!hasSubmitted) {
                                    hasSubmitted = true
                                    val fillScript = scriptGenerator.buildFillAndSubmitScript(
                                        config = config,
                                        username = request.username,
                                        password = request.password
                                    )
                                    view.evaluateJavascript(fillScript) { rawSubmit ->
                                        if (completed) return@evaluateJavascript
                                        val submitJson = parseJsonString(rawSubmit)
                                        val status = submitJson?.optString("status").orEmpty()
                                        if (status == "FORM_NOT_FOUND" || status == "SUBMIT_CONTROL_NOT_FOUND") {
                                            finish(
                                                AuthenticationResult.UnsupportedPortal(
                                                    reason = "Login form layout could not be automated ($status)",
                                                    portalUrl = url
                                                )
                                            )
                                        } else {
                                            // Support SPA portals that update DOM asynchronously without navigation
                                            CoroutineScope(mainDispatcher).launch {
                                                delay(2_200L)
                                                if (!completed && webView != null) {
                                                    webView?.evaluateJavascript(
                                                        scriptGenerator.buildInspectOutcomeScript(config)
                                                    ) { spaRaw ->
                                                        if (completed) return@evaluateJavascript
                                                        val spaJson = parseJsonString(spaRaw)
                                                        when (spaJson?.optString("outcome")) {
                                                            "INVALID_CREDENTIALS" -> finish(
                                                                AuthenticationResult.InvalidCredentials("Portal rejected credentials")
                                                            )
                                                            "SESSION_ACTIVE" -> finish(
                                                                AuthenticationResult.SessionAlreadyActive()
                                                            )
                                                            "LIKELY_SUCCESS" -> finish(
                                                                AuthenticationResult.Success()
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    continuation.invokeOnCancellation {
                        view.post { finish(AuthenticationResult.Timeout("Authentication cancelled")) }
                    }

                    view.loadUrl(request.portalUrl)
                } catch (e: Exception) {
                    finish(
                        AuthenticationResult.UnknownError(
                            e.message ?: "WebView initialization failed"
                        )
                    )
                }
            }
        }

    private fun parseJsonString(rawEvaluateResult: String?): JSONObject? {
        if (rawEvaluateResult.isNullOrBlank() || rawEvaluateResult == "null") return null
        return runCatching {
            val unquoted = if (rawEvaluateResult.startsWith("\"")) {
                JSONObject("{\"v\":$rawEvaluateResult}").getString("v")
            } else {
                rawEvaluateResult
            }
            JSONObject(unquoted)
        }.getOrNull()
    }
}
