package study.telecom.telecom_billing.account.api

import jakarta.validation.constraints.NotNull

data class AccountPackageActivationRequest(@field:NotNull val active: Boolean?)

data class AccountPackageActivationResponse(val accountId: Long, val packageId: Long, val active: Boolean)
