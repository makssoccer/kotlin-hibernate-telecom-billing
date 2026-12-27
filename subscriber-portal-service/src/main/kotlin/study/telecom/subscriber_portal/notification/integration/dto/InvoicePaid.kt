package study.telecom.subscriber_portal.notification.integration.dto

import com.fasterxml.jackson.annotation.JsonProperty
import java.time.Instant

data class InvoicePaid(
    @param:JsonProperty(required = true) val accountId: Long,
    @param:JsonProperty(required = true) val invoiceId: Long,
    @param:JsonProperty(required = true) val paidAt: Instant
)
