package com.campusconnect.domain.usecases

import com.campusconnect.domain.models.AccountSelectionMode
import com.campusconnect.domain.models.AuthenticationResult
import javax.inject.Inject
import javax.inject.Singleton

sealed class RetryDecision {
    data class FallbackToNextAccount(val accountCooldownMs: Long) : RetryDecision()
    data class RetrySameAccount(val delayMs: Long) : RetryDecision()
    data object VerifyConnectivityOnly : RetryDecision()
    data class RequireManualIntervention(val reason: String) : RetryDecision()
    data class FailTerminal(val reason: String) : RetryDecision()
}

@Singleton
class RetryPolicyEvaluator @Inject constructor() {

    fun evaluate(
        result: AuthenticationResult,
        mode: AccountSelectionMode,
        attemptNumber: Int,
        retryLimit: Int,
        retryCooldownSeconds: Int
    ): RetryDecision {
        val baseCooldownMs = retryCooldownSeconds.coerceAtLeast(5) * 1000L

        return when (result) {
            is AuthenticationResult.Success -> {
                RetryDecision.VerifyConnectivityOnly
            }

            is AuthenticationResult.SessionAlreadyActive -> {
                RetryDecision.VerifyConnectivityOnly
            }

            is AuthenticationResult.InvalidCredentials -> {
                // Apply a longer account-specific cooldown to prevent account lockouts
                val accountCooldown = (baseCooldownMs * 2).coerceAtLeast(60_000L)
                if (mode == AccountSelectionMode.SMART_FALLBACK && attemptNumber < retryLimit) {
                    RetryDecision.FallbackToNextAccount(accountCooldownMs = accountCooldown)
                } else {
                    RetryDecision.FailTerminal(result.reason)
                }
            }

            is AuthenticationResult.UnsupportedPortal -> {
                RetryDecision.RequireManualIntervention(result.reason)
            }

            is AuthenticationResult.NetworkError,
            is AuthenticationResult.PortalUnavailable,
            is AuthenticationResult.Timeout,
            is AuthenticationResult.UnknownError -> {
                val reason = when (result) {
                    is AuthenticationResult.NetworkError -> result.reason
                    is AuthenticationResult.PortalUnavailable -> result.reason
                    is AuthenticationResult.Timeout -> result.reason
                    is AuthenticationResult.UnknownError -> result.reason
                    else -> "Authentication failed"
                }
                if (attemptNumber < retryLimit) {
                    // Never switch accounts on network/portal outages; retry with backoff
                    val multiplier = attemptNumber.coerceIn(1, 4)
                    RetryDecision.RetrySameAccount(delayMs = baseCooldownMs * multiplier)
                } else {
                    RetryDecision.FailTerminal(reason)
                }
            }
        }
    }
}
