package study.telecom.telecom_billing.account.api.dto

import java.math.BigDecimal

data class BillingAccountResponse(
    val id: Long,
    val subscriberId: Long,
    val balance: BigDecimal,
    val creditLimit: BigDecimal
)
