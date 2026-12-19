package study.telecom.telecom_billing.account.persistence

import jakarta.persistence.Access
import jakarta.persistence.AccessType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Access(AccessType.FIELD)
@Table(name = "outbox_events")
open class OutboxEvent protected constructor() {
    @field:Id
    @field:Column(name = "event_id", nullable = false)
    open lateinit var eventId: UUID
        protected set

    @field:Column(name = "account_id", nullable = false)
    open var accountId: Long = 0
        protected set

    @field:Column(name = "invoice_id", nullable = false)
    private var invoiceId: Long = 0

    @field:Column(nullable = false, columnDefinition = "text")
    open lateinit var payload: String
        protected set

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 30)
    private var status: OutboxStatus = OutboxStatus.NEW

    @field:Column(name = "attempt_count", nullable = false)
    open var attemptCount: Int = 0
        protected set

    @field:Column(name = "created_at", nullable = false)
    private lateinit var createdAt: Instant

    @field:Column(name = "published_at")
    private var publishedAt: Instant? = null

    @field:Column(name = "processed_at")
    private var processedAt: Instant? = null

    @field:Column(name = "next_attempt_at")
    private var nextAttemptAt: Instant? = null

    @field:Column(name = "error_code", columnDefinition = "text")
    private var errorCode: String? = null

    @field:Column(name = "error_message", columnDefinition = "text")
    private var errorMessage: String? = null

    constructor(eventId: UUID, accountId: Long, invoiceId: Long, payload: String, createdAt: Instant) : this() {
        this.eventId = eventId
        this.accountId = accountId
        this.invoiceId = invoiceId
        this.payload = payload
        this.createdAt = createdAt
    }

    internal open fun tryStartProcessing(maxAttempts: Int, processingDeadline: Instant): Boolean {
        check(status == OutboxStatus.NEW || status == OutboxStatus.FAILED || status == OutboxStatus.PROCESSING)
        val permanentError = hasPermanentError()
        if (attemptCount >= maxAttempts || permanentError) {
            if (status == OutboxStatus.PROCESSING && !permanentError) {
                errorCode = "PROCESSING_TIMEOUT"
                errorMessage = "Истекло время последней попытки публикации"
            } else if (errorMessage == null) {
                errorMessage = "Повторная публикация невозможна: ${errorCode ?: "исчерпан лимит попыток"}"
            }
            status = OutboxStatus.DEAD
            nextAttemptAt = null
            return false
        }
        status = OutboxStatus.PROCESSING
        attemptCount++
        // В PROCESSING это срок захвата, в FAILED — время следующей попытки.
        nextAttemptAt = processingDeadline
        return true
    }

    internal open fun markAwaitingResult(attempt: Int, time: Instant) {
        if (attempt <= 0 || attempt != attemptCount) return
        if (publishedAt == null) publishedAt = time
        // Ранний ответ Portal уже мог перевести событие в итоговый статус.
        if (status == OutboxStatus.PROCESSING) {
            status = OutboxStatus.AWAITING_RESULT
            nextAttemptAt = null
        }
    }

    internal open fun markSendFailed(attempt: Int, code: String, reason: String, retryAt: Instant?) {
        if (attempt <= 0 || attempt != attemptCount || status != OutboxStatus.PROCESSING) return
        recordFailure(code, reason, retryAt)
    }

    internal open fun recordPortalResult(
        attempt: Int, result: OutboxStatus, errorCode: String?, errorMessage: String?, time: Instant, retryAt: Instant?
    ) {
        check(result == OutboxStatus.SUCCESS || result == OutboxStatus.FAILED)
        // Под блокировкой строки сверяем попытку и принимаем ранний ответ ещё в PROCESSING.
        if (attempt <= 0 || attempt != attemptCount) return
        if (status != OutboxStatus.PROCESSING && status != OutboxStatus.AWAITING_RESULT) return

        if (result == OutboxStatus.SUCCESS) {
            status = OutboxStatus.SUCCESS
            processedAt = time
            nextAttemptAt = null
            this.errorCode = null
            this.errorMessage = null
        } else {
            recordFailure(errorCode, errorMessage, retryAt)
        }
    }

    private fun recordFailure(code: String?, message: String?, retryAt: Instant?) {
        errorCode = code
        errorMessage = message?.takeUnless { it.isBlank() } ?: "Портал сообщил об ошибке обработки без описания"
        nextAttemptAt = retryAt.takeUnless { hasPermanentError() }
        status = if (nextAttemptAt == null) OutboxStatus.DEAD else OutboxStatus.FAILED
    }

    private fun hasPermanentError(): Boolean =
        when (errorCode) {
            "VALIDATION_ERROR", "DESERIALIZATION_ERROR", NON_RETRYABLE_SEND_ERROR -> true
            else -> false
        }

    companion object {
        internal const val NON_RETRYABLE_SEND_ERROR = "NON_RETRYABLE_SEND_ERROR"
    }
}
