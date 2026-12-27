package study.telecom.subscriber_portal.notification.domain

import jakarta.persistence.Access
import jakarta.persistence.AccessType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Access(AccessType.FIELD)
@Table(name = "kafka_message_audit")
open class KafkaMessageAudit protected constructor() {
    enum class Status { SUCCESS, FAILED, DUPLICATE }

    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    private var id: Long? = null

    @field:Column(name = "event_id")
    private var eventId: UUID? = null

    private var attempt: Int? = null

    @field:Column(nullable = false, length = 249)
    private lateinit var topic: String

    @field:Column(name = "partition_id", nullable = false)
    private var partitionId: Int = 0

    @field:Column(name = "message_offset", nullable = false)
    private var messageOffset: Long = 0

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 10)
    private var status: Status = Status.SUCCESS

    @field:Column(name = "error_code", columnDefinition = "text")
    private var errorCode: String? = null

    @field:Column(name = "error_message", columnDefinition = "text")
    private var errorMessage: String? = null

    @field:Column(name = "received_at", nullable = false)
    private lateinit var receivedAt: Instant

    @field:Column(name = "processed_at", nullable = false)
    private lateinit var processedAt: Instant

    constructor(
        eventId: UUID?, attempt: Int?, topic: String, partitionId: Int, messageOffset: Long,
        receivedAt: Instant, status: Status, errorCode: String? = null, errorMessage: String? = null
    ) : this() {
        this.eventId = eventId
        this.attempt = attempt
        this.topic = topic
        this.partitionId = partitionId
        this.messageOffset = messageOffset
        this.receivedAt = receivedAt
        this.status = status
        this.errorCode = errorCode
        this.errorMessage = errorMessage
    }

    internal fun complete(duplicate: Boolean = false) {
        if (duplicate) status = Status.DUPLICATE
        processedAt = Instant.now()
    }
}
