package com.campusconnect

import com.campusconnect.domain.models.AccountSelectionMode
import com.campusconnect.domain.models.AuthenticationAccount
import com.campusconnect.domain.models.CollegeProfile
import com.campusconnect.domain.usecases.AccountSelectionEngine
import com.campusconnect.domain.usecases.AccountSelectionOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountSelectionEngineTest {

    private val engine = AccountSelectionEngine()
    private val now = 100_000L

    private val profile = CollegeProfile(id = 1L, name = "Campus", defaultAccountId = 2L)
    private val accounts = listOf(
        AuthenticationAccount(id = 1L, profileId = 1L, displayName = "Backup 1", username = "u1", priority = 1, isEnabled = true),
        AuthenticationAccount(id = 2L, profileId = 1L, displayName = "Default", username = "u2", priority = 2, isEnabled = true),
        AuthenticationAccount(id = 3L, profileId = 1L, displayName = "Cooldown", username = "u3", priority = 3, isEnabled = true, cooldownUntilMs = now + 50_000L),
        AuthenticationAccount(id = 4L, profileId = 1L, displayName = "Disabled", username = "u4", priority = 0, isEnabled = false)
    )

    @Test
    fun `manual mode prompts selection unless explicit account provided`() {
        val manual = engine.selectAccount(AccountSelectionMode.MANUAL, profile, accounts, now)
        assertTrue(manual is AccountSelectionOutcome.RequiresManualSelection)

        val explicit = engine.selectAccount(AccountSelectionMode.MANUAL, profile, accounts, now, explicitAccountId = 1L)
        assertEquals(1L, (explicit as AccountSelectionOutcome.Selected).account.id)
    }

    @Test
    fun `default mode selects default account and refuses fallback when excluded`() {
        val selected = engine.selectAccount(AccountSelectionMode.DEFAULT, profile, accounts, now)
        assertEquals(2L, (selected as AccountSelectionOutcome.Selected).account.id)

        val excluded = engine.selectAccount(
            AccountSelectionMode.DEFAULT,
            profile,
            accounts,
            now,
            excludedAccountIds = setOf(2L)
        )
        assertTrue(excluded is AccountSelectionOutcome.NoEligibleAccount)
    }

    @Test
    fun `smart fallback prefers default then falls back by priority skipping cooldown`() {
        val first = engine.selectAccount(AccountSelectionMode.SMART_FALLBACK, profile, accounts, now)
        assertEquals(2L, (first as AccountSelectionOutcome.Selected).account.id)

        val fallback = engine.selectAccount(
            AccountSelectionMode.SMART_FALLBACK,
            profile,
            accounts,
            now,
            excludedAccountIds = setOf(2L)
        )
        assertEquals(1L, (fallback as AccountSelectionOutcome.Selected).account.id)

        val exhausted = engine.selectAccount(
            AccountSelectionMode.SMART_FALLBACK,
            profile,
            accounts,
            now,
            excludedAccountIds = setOf(2L, 1L)
        )
        assertTrue(exhausted is AccountSelectionOutcome.NoEligibleAccount)
    }
}
