package study.telecom.subscriber_portal.notification.application

import java.time.Instant
import java.util.UUID
import org.hibernate.SessionFactory
import org.springframework.stereotype.Service
import study.telecom.subscriber_portal.notification.domain.KafkaMessageAudit
import study.telecom.subscriber_portal.notification.domain.Notification
import study.telecom.subscriber_portal.notification.persistence.NotificationRepository

@Service
class NotificationService(private val sessions: SessionFactory, private val notifications: NotificationRepository) {
    fun record(eventId: UUID, accountId: Long, invoiceId: Long, paidAt: Instant, audit: KafkaMessageAudit) {
        sessions.inTransaction { session ->
            val inserted = notifications.insert(session, eventId, accountId, invoiceId, paidAt)
            audit.complete(duplicate = !inserted)
            notifications.insertAudit(session, audit)
        }
    }

    fun recordFailure(audit: KafkaMessageAudit) {
        sessions.inTransaction { session ->
            audit.complete()
            notifications.insertAudit(session, audit)
        }
    }

    fun findByAccountId(accountId: Long): List<Notification> =
        sessions.fromTransaction { session -> notifications.findByAccountId(session, accountId) }
}
