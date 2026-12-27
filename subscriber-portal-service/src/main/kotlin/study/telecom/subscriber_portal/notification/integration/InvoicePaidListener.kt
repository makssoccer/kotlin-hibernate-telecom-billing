package study.telecom.subscriber_portal.notification.integration

import java.nio.charset.StandardCharsets.UTF_8
import java.time.Instant
import java.util.UUID
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.support.KafkaHeaders
import org.springframework.messaging.handler.annotation.Header
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.stereotype.Component
import study.telecom.subscriber_portal.notification.application.NotificationService
import study.telecom.subscriber_portal.notification.domain.KafkaMessageAudit
import study.telecom.subscriber_portal.notification.integration.dto.InvoicePaid
import study.telecom.subscriber_portal.notification.integration.dto.InvoicePaidResult
import study.telecom.subscriber_portal.notification.integration.dto.ProcessingStatus
import tools.jackson.core.JacksonException

@Component
class InvoicePaidListener(
    private val reader: InvoicePaidReader,
    private val notifications: NotificationService,
    private val errors: InvoicePaidErrorHandler,
    private val results: InvoicePaidResultPublisher
) {
    private val logger = LoggerFactory.getLogger(InvoicePaidListener::class.java)

    @KafkaListener(topics = ["\${portal.invoice-paid.topic}"])
    fun consume(
        @Header("eventId", required = false) eventIdHeader: ByteArray?,
        @Header("attempt", required = false) attemptHeader: ByteArray?,
        @Header(KafkaHeaders.RECEIVED_TOPIC) topic: String,
        @Header(KafkaHeaders.RECEIVED_PARTITION) partition: Int,
        @Header(KafkaHeaders.OFFSET) offset: Long,
        @Payload(required = false) payload: String?
    ) {
        //TODO сделать так чтобы сообщение которые падает с ошибкой не перечитывалось или сделать ограниченное колличество ретраев
        // TODO: добавить аудит ошибок и определить политику для лишних полей JSON.
        val receivedAt = Instant.now()
        val eventId = eventIdHeader?.toString(UTF_8)?.let(::parseEventId)
        val attempt = attemptHeader?.toString(UTF_8)?.toIntOrNull()?.takeIf { it > 0 }

        fun audit(status: KafkaMessageAudit.Status, error: InvoicePaidResult? = null) =
            KafkaMessageAudit(eventId, attempt, topic, partition, offset, receivedAt, status, error?.errorCode, error?.errorMessage)

        if (eventId == null || attempt == null) {
            // TODO: отдельно обработать некорректные сообщения без UUID для корреляции.
            val message = if (eventId == null) "Заголовок eventId отсутствует или не содержит UUID"
            else "Заголовок attempt отсутствует или не содержит положительное целое число"
            recordFailure(audit(KafkaMessageAudit.Status.FAILED, InvoicePaidResult.invalid(message)), topic, partition, offset)
            return
        }

        val result = process(payload, eventId, audit(KafkaMessageAudit.Status.SUCCESS))
        if (result.status == ProcessingStatus.FAILED) {
            // Транзакция уведомления уже завершилась. Ошибку пишем отдельной строкой.
            recordFailure(audit(KafkaMessageAudit.Status.FAILED, result), topic, partition, offset)
        }
        // Ошибка возврата результата не меняет исход уже завершённой транзакции.
        results.send(eventId, attempt, result)
    }

    private fun recordFailure(audit: KafkaMessageAudit, topic: String, partition: Int, offset: Long) {
        try {
            notifications.recordFailure(audit)
        } catch (e: RuntimeException) {
            logger.error("Could not audit failed Kafka delivery at {}-{} offset {} ({})", topic, partition, offset, e.javaClass.simpleName)
        }
    }

    private fun process(payload: String?, eventId: UUID, audit: KafkaMessageAudit): InvoicePaidResult {
        val event = try {
            payload?.let(reader::read)
        } catch (e: JacksonException) {
            //todo предустомртеь случаи некорректной сериализации(лишние поля, Null  ожидаемых полях)
            // сделать таблицу аудита в любом случе отправить ответ для сервиса отправки
            // добавить поле Outbox статус результатом оброботки портала
            // отправить сообщение для сервиса откуда отправляется о результате обработки сообщение обработана или писать ошибку при обработке
            // после ошибочной обработки скипать сообщение чтобы не было ретраев кафки, скипнуть offset
            return errors.unreadable(reader.findMissingField(payload), e)
        }
        if (event == null) return errors.unreadable()

        val problem = validationProblem(event)
        if (problem != null) return InvoicePaidResult.invalid(problem)

        try {
            notifications.record(eventId, event.accountId, event.invoiceId, event.paidAt, audit)
        } catch (e: RuntimeException) {
            return errors.processingFailure(eventId, e)
        }
        return InvoicePaidResult(ProcessingStatus.SUCCESS)
    }

    private fun validationProblem(event: InvoicePaid): String? =
        when {
            event.accountId == 0L -> "Поле accountId не может равняться нулю"
            event.invoiceId == 0L -> "Поле invoiceId не может равняться нулю"
            else -> null
        }

    private fun parseEventId(value: String): UUID? =
        try {
            UUID.fromString(value).takeIf { it.toString().equals(value, ignoreCase = true) }
        } catch (_: IllegalArgumentException) {
            null
        }
}
