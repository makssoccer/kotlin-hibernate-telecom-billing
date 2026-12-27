package study.telecom.telecom_billing.account.api.dto

import java.math.BigDecimal

data class InvoiceItemResponse(
    val packageId: Long,
    val packageTitle: String,
    val amount: BigDecimal
)
