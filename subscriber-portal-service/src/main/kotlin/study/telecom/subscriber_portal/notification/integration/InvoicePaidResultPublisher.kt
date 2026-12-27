package study.telecom.subscriber_portal.notification.integration

import java.nio.charset.StandardCharsets.UTF_8
import java.util.UUID
import java.util.concurrent.TimeUnit
import org.apache.kafka.clients.producer.ProducerRecord
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Component
import study.telecom.subscriber_portal.notification.integration.dto.InvoicePaidResult
import tools.jackson.databind.json.JsonMapper

@Component
class InvoicePaidResultPublisher(
    private val json: JsonMapper,
    private val kafka: KafkaTemplate<String, String>,
    @Value("\${portal.invoice-paid.result-topic}") private val topic: String
) {
    private val logger = LoggerFactory.getLogger(InvoicePaidResultPublisher::class.java)

    fun send(eventId: UUID, attempt: Int, result: InvoicePaidResult) {
        try {
            val record = ProducerRecord<String, String>(topic, json.writeValueAsString(result))
            record.headers().add("eventId", eventId.toString().toByteArray(UTF_8))
            record.headers().add("attempt", attempt.toString().toByteArray(UTF_8))
            kafka.send(record).get(6, TimeUnit.SECONDS)
        } catch (e: Exception) {
            if (e is InterruptedException) Thread.currentThread().interrupt()
            logger.error("Could not publish result for event {} attempt {}", eventId, attempt, e)
        }
    }
}
