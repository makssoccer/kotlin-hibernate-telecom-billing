package study.telecom.telecom_billing.account.api.dto

import java.math.BigDecimal

data class InvoiceResponse(
    val id: Long,
    val accountId: Long,
    val amount: BigDecimal,
    val billingMonth: String,
    val paid: Boolean
)
