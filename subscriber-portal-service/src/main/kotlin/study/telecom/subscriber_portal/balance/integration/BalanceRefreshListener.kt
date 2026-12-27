package study.telecom.subscriber_portal.balance.integration

import java.time.Duration
import org.apache.kafka.clients.consumer.Consumer
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.apache.kafka.clients.consumer.OffsetAndMetadata
import org.apache.kafka.common.KafkaException
import org.apache.kafka.common.TopicPartition
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import study.telecom.subscriber_portal.balance.application.BalanceRefreshRequested
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper

@Component
class BalanceRefreshListener(private val json: JsonMapper, private val events: ApplicationEventPublisher) {
    private val logger = LoggerFactory.getLogger(BalanceRefreshListener::class.java)

    @KafkaListener(
        topics = ["\${portal.balance-refresh.topic}"],
        groupId = "portal-balance-refresh",
        containerFactory = "balanceRefreshListenerFactory"
    )
    fun consume(record: ConsumerRecord<String, String>, consumer: Consumer<String, String>) {
        val partition = TopicPartition(record.topic(), record.partition())
        try {
            // До SSE подтверждаем именно следующий офсет этого раздела на потоке consumer.
            consumer.commitSync(mapOf(partition to OffsetAndMetadata(record.offset() + 1)), Duration.ofSeconds(2))
        } catch (e: KafkaException) {
            logger.warn("Balance refresh offset was not confirmed ({})", e.javaClass.simpleName)
            return
        }

        val event = try {
            json.readValue(record.value(), BalanceRefreshRequested::class.java)
        } catch (_: JacksonException) {
            logger.warn("Invalid balance refresh event")
            return
        }
        events.publishEvent(event)
    }
}
