package com.campusconnect

import com.campusconnect.domain.models.AccountSelectionMode
import com.campusconnect.domain.models.AuthenticationResult
import com.campusconnect.domain.usecases.RetryDecision
import com.campusconnect.domain.usecases.RetryPolicyEvaluator
import org.junit.Assert.assertTrue
import org.junit.Test

class RetryPolicyEvaluatorTest {

    private val evaluator = RetryPolicyEvaluator()

    @Test
    fun `invalid credentials triggers fallback only in smart fallback mode`() {
        val fallback = evaluator.evaluate(
            result = AuthenticationResult.InvalidCredentials("bad password"),
            mode = AccountSelectionMode.SMART_FALLBACK,
            attemptNumber = 1,
            retryLimit = 3,
            retryCooldownSeconds = 30
        )
        assertTrue(fallback is RetryDecision.FallbackToNextAccount)

        val defaultMode = evaluator.evaluate(
            result = AuthenticationResult.InvalidCredentials("bad password"),
            mode = AccountSelectionMode.DEFAULT,
            attemptNumber = 1,
            retryLimit = 3,
            retryCooldownSeconds = 30
        )
        assertTrue(defaultMode is RetryDecision.FailTerminal)
    }

    @Test
    fun `network error retries same account and never switches accounts`() {
        val decision = evaluator.evaluate(
            result = AuthenticationResult.NetworkError("DNS failed", isDnsFailure = true),
            mode = AccountSelectionMode.SMART_FALLBACK,
            attemptNumber = 1,
            retryLimit = 3,
            retryCooldownSeconds = 20
        )
        assertTrue(decision is RetryDecision.RetrySameAccount)

        val exhausted = evaluator.evaluate(
            result = AuthenticationResult.Timeout("Timed out"),
            mode = AccountSelectionMode.SMART_FALLBACK,
            attemptNumber = 3,
            retryLimit = 3,
            retryCooldownSeconds = 20
        )
        assertTrue(exhausted is RetryDecision.FailTerminal)
    }

    @Test
    fun `unsupported portal requests manual intervention`() {
        val decision = evaluator.evaluate(
            result = AuthenticationResult.UnsupportedPortal("CAPTCHA found"),
            mode = AccountSelectionMode.SMART_FALLBACK,
            attemptNumber = 1,
            retryLimit = 3,
            retryCooldownSeconds = 20
        )
        assertTrue(decision is RetryDecision.RequireManualIntervention)
    }
}
