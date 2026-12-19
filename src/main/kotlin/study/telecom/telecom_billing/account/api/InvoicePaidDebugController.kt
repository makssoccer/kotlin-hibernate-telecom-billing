package study.telecom.telecom_billing.account.api

import java.math.BigDecimal
import java.nio.charset.StandardCharsets.UTF_8
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.UUID
import org.hibernate.SessionFactory
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import study.telecom.telecom_billing.account.domain.BillingAccount
import study.telecom.telecom_billing.account.persistence.OutboxEvent

@Profile("local")
@RestController
class InvoicePaidDebugController(private val sessions: SessionFactory) {
    @PostMapping(
        "/api/debug/invoice-paid",
        consumes = [MediaType.TEXT_PLAIN_VALUE, MediaType.APPLICATION_JSON_VALUE]
    )
    fun publish(@RequestBody(required = false) body: ByteArray?): ResponseEntity<Map<String, Any>> {
        val accountId = -7201L
        val eventId = UUID.randomUUID()
        val payload = body?.toString(UTF_8).orEmpty()
        val invoiceId = sessions.fromTransaction { session ->
            val account = session.find(BillingAccount::class.java, accountId)
                ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Демонстрационный лицевой счёт -7201 не найден")
            val invoice = account.issueInvoice(BigDecimal("1.00"), YearMonth.now(ZoneOffset.UTC))
            // Сразу помечаем демо-квитанцию оплаченной, чтобы потом её нельзя было оплатить со списанием.
            invoice.markPaid()
            session.persist(invoice)
            val id = requireNotNull(invoice.id)
            session.persist(OutboxEvent(eventId, accountId, id, payload, Instant.now()))
            id
        }
        return ResponseEntity.accepted().body(mapOf("eventId" to eventId, "invoiceId" to invoiceId))
    }
}
