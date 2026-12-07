package study.telecom.telecom_billing.account.api.dto

data class AccountPackageActivationResponse(val accountId: Long, val packageId: Long, val active: Boolean)
