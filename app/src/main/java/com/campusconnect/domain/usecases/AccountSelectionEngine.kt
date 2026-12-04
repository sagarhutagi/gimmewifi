package com.campusconnect.domain.usecases

import com.campusconnect.domain.models.AccountSelectionMode
import com.campusconnect.domain.models.AuthenticationAccount
import com.campusconnect.domain.models.CollegeProfile
import javax.inject.Inject
import javax.inject.Singleton

sealed class AccountSelectionOutcome {
    data class Selected(val account: AuthenticationAccount) : AccountSelectionOutcome()
    data class RequiresManualSelection(val candidates: List<AuthenticationAccount>) : AccountSelectionOutcome()
    data class NoEligibleAccount(val reason: String) : AccountSelectionOutcome()
}

@Singleton
class AccountSelectionEngine @Inject constructor() {

    fun selectAccount(
        mode: AccountSelectionMode,
        profile: CollegeProfile,
        accounts: List<AuthenticationAccount>,
        nowMs: Long,
        explicitAccountId: Long? = null,
        excludedAccountIds: Set<Long> = emptySet()
    ): AccountSelectionOutcome {
        val enabledAccounts = accounts
            .filter { it.isEnabled }
            .sortedWith(compareBy<AuthenticationAccount> { it.priority }.thenBy { it.createdAt })

        if (enabledAccounts.isEmpty()) {
            return AccountSelectionOutcome.NoEligibleAccount("No enabled authentication accounts configured")
        }

        if (explicitAccountId != null) {
            val explicit = enabledAccounts.firstOrNull { it.id == explicitAccountId }
                ?: return AccountSelectionOutcome.NoEligibleAccount("Selected account is disabled or missing")
            return AccountSelectionOutcome.Selected(explicit)
        }

        return when (mode) {
            AccountSelectionMode.MANUAL -> {
                AccountSelectionOutcome.RequiresManualSelection(enabledAccounts)
            }

            AccountSelectionMode.DEFAULT -> {
                val defaultAccount = profile.defaultAccountId?.let { defId ->
                    enabledAccounts.firstOrNull { it.id == defId }
                } ?: enabledAccounts.first()

                when {
                    defaultAccount.id in excludedAccountIds ->
                        AccountSelectionOutcome.NoEligibleAccount(
                            "Default account ${defaultAccount.displayName} already failed this attempt"
                        )
                    defaultAccount.isInCooldown(nowMs) ->
                        AccountSelectionOutcome.NoEligibleAccount(
                            "Default account ${defaultAccount.displayName} is in cooldown"
                        )
                    else -> AccountSelectionOutcome.Selected(defaultAccount)
                }
            }

            AccountSelectionMode.SMART_FALLBACK -> {
                val eligible = enabledAccounts.filter {
                    it.id !in excludedAccountIds && !it.isInCooldown(nowMs)
                }
                if (eligible.isEmpty()) {
                    return AccountSelectionOutcome.NoEligibleAccount(
                        "All enabled accounts are in cooldown or already attempted"
                    )
                }
                val preferred = profile.defaultAccountId?.let { defId ->
                    eligible.firstOrNull { it.id == defId }
                } ?: eligible.first()
                AccountSelectionOutcome.Selected(preferred)
            }
        }
    }
}
