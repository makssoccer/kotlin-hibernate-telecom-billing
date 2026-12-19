package study.telecom.telecom_billing.account.application

import java.time.Duration
import java.time.Instant
import java.util.UUID
import org.hibernate.SessionFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.convert.DurationStyle
import org.springframework.stereotype.Service
import study.telecom.telecom_billing.account.persistence.OutboxEvent
import study.telecom.telecom_billing.account.persistence.OutboxRepository
import study.telecom.telecom_billing.account.persistence.OutboxStatus

@Service
class OutboxService(
    private val sessions: SessionFactory,
    private val outbox: OutboxRepository,
    @Value("\${telecom.outbox.max-attempts}") private val maxAttempts: Int,
    @Value("\${telecom.outbox.processing-timeout}") processingTimeout: String,
    @Value("\${telecom.outbox.retry-delays}") retryDelays: String
) {
    private val processingTimeout = positiveDuration(processingTimeout)
    private val retryDelays = retryDelays.split(',').map(::positiveDuration)

    init {
        require(maxAttempts > 0) { "telecom.outbox.max-attempts must be positive" }
    }

    fun claimBatch(limit: Int): List<OutboxEvent> =
        sessions.fromTransaction { session ->
            val now = Instant.now()
            val deadline = now.plus(processingTimeout)
            outbox.findReadyForUpdate(session, limit, now).filter { it.tryStartProcessing(maxAttempts, deadline) }
        }

    fun markAwaitingResult(eventId: UUID, attempt: Int) {
        sessions.inTransaction { session -> outbox.findForUpdate(session, eventId)?.markAwaitingResult(attempt, Instant.now()) }
    }

    fun markSendFailed(eventId: UUID, attempt: Int, code: String, reason: String) {
        sessions.inTransaction { session ->
            outbox.findForUpdate(session, eventId)?.markSendFailed(attempt, code, reason, retryAt(attempt, Instant.now()))
        }
    }

    fun recordPortalResult(eventId: UUID, attempt: Int, status: OutboxStatus, errorCode: String?, errorMessage: String?) {
        sessions.inTransaction { session ->
            val event = outbox.findForUpdate(session, eventId) ?: return@inTransaction
            val now = Instant.now()
            event.recordPortalResult(attempt, status, errorCode, errorMessage, now, retryAt(attempt, now))
        }
    }

    private fun retryAt(attempt: Int, now: Instant): Instant? {
        if (attempt <= 0 || attempt >= maxAttempts) return null
        // Первая ошибка берёт первую задержку. После конца списка используем последнюю.
        return now.plus(retryDelays[(attempt - 1).coerceAtMost(retryDelays.lastIndex)])
    }

    private fun positiveDuration(value: String): Duration =
        DurationStyle.detectAndParse(value.trim()).also {
            require(!it.isZero && !it.isNegative) { "Outbox duration must be positive: $value" }
        }
}
