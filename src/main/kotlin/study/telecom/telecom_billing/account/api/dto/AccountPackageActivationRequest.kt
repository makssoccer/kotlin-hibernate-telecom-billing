package study.telecom.telecom_billing.account.api.dto

import jakarta.validation.constraints.NotNull

data class AccountPackageActivationRequest(@field:NotNull val active: Boolean?)
