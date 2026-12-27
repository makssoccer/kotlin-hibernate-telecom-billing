package study.telecom.telecom_billing.account.integration

import jakarta.annotation.PreDestroy
import java.time.Duration
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerConfig
import org.apache.kafka.clients.producer.ProducerRecord
import org.apache.kafka.common.serialization.StringSerializer
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper

@Component
class BalanceRefreshPublisher(
    private val json: JsonMapper,
    @Value("\${spring.kafka.bootstrap-servers}") brokers: String,
    @Value("\${telecom.balance-refresh.topic}") private val topic: String
) {
    private data class BalanceRefreshRequested(val accountId: Long)

    private val logger = LoggerFactory.getLogger(BalanceRefreshPublisher::class.java)
    // Producer принадлежит этой обёртке и не участвует в автоконфигурации транзакций оплаты.
    private val producer = lazy {
        KafkaProducer(
            mapOf(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG to brokers,
                ProducerConfig.RETRIES_CONFIG to 0,
                ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG to false,
                ProducerConfig.ACKS_CONFIG to "1",
                ProducerConfig.MAX_BLOCK_MS_CONFIG to 500,
                ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG to 3000,
                ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG to 5000
            ),
            StringSerializer(),
            StringSerializer()
        )
    }

    private val executor = ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS, ArrayBlockingQueue(32))

    fun requestRefresh(accountId: Long) {
        try {
            executor.execute {
                try {
                    val payload = json.writeValueAsString(BalanceRefreshRequested(accountId))
                    producer.value.send(ProducerRecord(topic, accountId.toString(), payload)) { _, error ->
                        if (error != null) logger.warn("Balance refresh was not sent ({})", error.javaClass.simpleName)
                    }
                } catch (e: RuntimeException) {
                    logger.warn("Balance refresh was not sent ({})", e.javaClass.simpleName)
                }
            }
        } catch (_: RejectedExecutionException) {
            logger.warn("Balance refresh was dropped because the queue is unavailable")
        }
    }

    @PreDestroy
    fun close() {
        executor.shutdownNow()
        try {
            executor.awaitTermination(1, TimeUnit.SECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } finally {
            if (producer.isInitialized()) producer.value.close(Duration.ofSeconds(1))
        }
    }
}
