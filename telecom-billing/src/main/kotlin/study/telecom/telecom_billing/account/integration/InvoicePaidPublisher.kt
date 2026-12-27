package study.telecom.telecom_billing.account.integration

import java.nio.charset.StandardCharsets.UTF_8
import java.util.concurrent.CompletableFuture
import org.apache.kafka.clients.producer.ProducerRecord
import org.springframework.beans.factory.annotation.Value
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.support.SendResult
import org.springframework.stereotype.Component
import study.telecom.telecom_billing.account.persistence.OutboxEvent

@Component
class InvoicePaidPublisher(
    private val kafka: KafkaTemplate<String, String>,
    @Value("\${telecom.invoice-paid.topic}") private val topic: String
) {
    fun send(event: OutboxEvent): CompletableFuture<SendResult<String, String>> =
        try {
            // todo реализовать консьюмер который бы обработал бы сообщение об успешной обработке и об ошибке с сервиса портала
            // после чего написать скрипт обновления статуса в outbox
            val record = ProducerRecord(topic, event.accountId.toString(), event.payload)
            // Заголовок позволяет Portal вернуть результат, даже если JSON не читается.
            record.headers().add("eventId", event.eventId.toString().toByteArray(UTF_8))
            record.headers().add("attempt", event.attemptCount.toString().toByteArray(UTF_8))
            kafka.send(record)
        } catch (e: Exception) {
            CompletableFuture.failedFuture(e)
        }
}
