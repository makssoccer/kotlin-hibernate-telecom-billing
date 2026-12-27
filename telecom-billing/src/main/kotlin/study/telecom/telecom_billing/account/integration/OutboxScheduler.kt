package study.telecom.telecom_billing.account.integration

import jakarta.annotation.PreDestroy
import java.util.UUID
import java.util.concurrent.CompletionException
import java.util.concurrent.Executors
import org.apache.kafka.common.errors.InvalidTopicException
import org.apache.kafka.common.errors.RecordBatchTooLargeException
import org.apache.kafka.common.errors.RecordTooLargeException
import org.apache.kafka.common.errors.SerializationException
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.kafka.KafkaException
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import study.telecom.telecom_billing.account.application.OutboxService
import study.telecom.telecom_billing.account.persistence.OutboxEvent.Companion.NON_RETRYABLE_SEND_ERROR

@Component
class OutboxScheduler(
    private val outbox: OutboxService,
    private val publisher: InvoicePaidPublisher,
    @Value("\${telecom.outbox.batch-size}") private val batchSize: Int
) {
    private val logger = LoggerFactory.getLogger(OutboxScheduler::class.java)
    private val outcomeExecutor = Executors.newSingleThreadExecutor()

    @Scheduled(fixedDelayString = "\${telecom.outbox.poll-interval}")
    fun publishPending() {
        // Захват уже закоммичен. Ожидание сети не удерживает блокировку строк.
        val batch = outbox.claimBatch(batchSize)
        for (event in batch) {
            val eventId = event.eventId
            val attempt = event.attemptCount
            // Обновление outbox выполняется отдельно от потока ввода-вывода Kafka.
            publisher.send(event).whenCompleteAsync({ result, error ->
                println(result)//TODo удалить
                recordOutcome(eventId, attempt, error)
            }, outcomeExecutor)
        }
    }

    private fun recordOutcome(eventId: UUID, attempt: Int, error: Throwable?) {
        try {
            if (error == null) {
                outbox.markAwaitingResult(eventId, attempt)
            } else {
                // Снимаем обёртки Spring Kafka и CompletableFuture, сохраняя исходный тип ошибки.
                var cause: Throwable = error
                while (cause is CompletionException || cause is KafkaException) {
                    cause = cause.cause ?: break
                }
                val code = when (cause) {
                    is SerializationException, is RecordTooLargeException,
                    is RecordBatchTooLargeException, is InvalidTopicException -> NON_RETRYABLE_SEND_ERROR
                    else -> "SEND_ERROR"
                }
                val reason = cause.javaClass.simpleName
                logger.warn("Invoice paid event {} publication failed ({})", eventId, reason)
                outbox.markSendFailed(eventId, attempt, code, reason)
            }
        } catch (e: RuntimeException) {
            logger.error("Could not save publication outcome for event {} ({})", eventId, e.javaClass.simpleName)
        }
    }

    @PreDestroy
    fun close() {
        outcomeExecutor.shutdown()
    }
}
