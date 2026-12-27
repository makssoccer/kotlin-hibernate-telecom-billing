package study.telecom.telecom_billing.account.integration

import java.nio.charset.StandardCharsets.UTF_8
import java.util.UUID
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.messaging.handler.annotation.Header
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.stereotype.Component
import study.telecom.telecom_billing.account.application.OutboxService
import study.telecom.telecom_billing.account.persistence.OutboxStatus
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper

@Component
class InvoicePaidResultListener(
    private val outbox: OutboxService,
    private val json: JsonMapper
) {
    private data class Result(
        val status: String?,
        val errorCode: String? = null,
        val errorMessage: String? = null
    )

    private val logger = LoggerFactory.getLogger(InvoicePaidResultListener::class.java)

    @KafkaListener(topics = ["\${telecom.invoice-paid.result-topic}"], groupId = "telecom-invoice-paid-results")
    fun consume(
        @Header("eventId", required = false) eventIdHeader: ByteArray?,
        @Header("attempt", required = false) attemptHeader: ByteArray?,
        @Payload(required = false) payload: String?
    ) {
        // Проверяем заголовки внутри listener, чтобы старый ответ не заблокировал раздел.
        val eventIdText = eventIdHeader?.toString(UTF_8)
        val eventId = try {
            eventIdText?.let(UUID::fromString)?.takeIf { it.toString().equals(eventIdText, ignoreCase = true) }
        } catch (_: IllegalArgumentException) {
            null
        }
        val attempt = attemptHeader?.toString(UTF_8)?.toIntOrNull()
        if (eventId == null || attempt == null || attempt <= 0) {
            logger.warn("Invoice paid result with invalid or missing headers was ignored")
            return
        }

        val result = try {
            payload?.let { json.readValue(it, Result::class.java) }
        } catch (_: JacksonException) {
            null
        }
        val status = when (result?.status) {
            "SUCCESS" -> OutboxStatus.SUCCESS
            "FAILED" -> OutboxStatus.FAILED
            else -> null
        }
        if (result == null || status == null) {
            logger.warn("Invalid invoice paid result was ignored")
            return
        }
        outbox.recordPortalResult(eventId, attempt, status, result.errorCode, result.errorMessage)
    }
}
