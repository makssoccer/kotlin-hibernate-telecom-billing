package study.telecom.telecom_billing.account.api.dto

import java.math.BigDecimal
import java.time.Instant

data class InvoiceResponse(
    val id: Long,
    val accountId: Long,
    val amount: BigDecimal,
    val billingMonth: String,
    val paid: Boolean,
    val issuedAt: Instant?,
    val paidAt: Instant?,
    val items: List<InvoiceItemResponse>,
    val deviceOffers: List<DeviceOfferResponse> = emptyList()
)
