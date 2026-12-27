package study.telecom.subscriber_portal.notification.persistence

import java.time.Instant
import java.util.UUID
import org.hibernate.Session
import org.springframework.stereotype.Repository
import study.telecom.subscriber_portal.notification.domain.KafkaMessageAudit
import study.telecom.subscriber_portal.notification.domain.Notification

@Repository
class NotificationRepository {
    fun insert(session: Session, eventId: UUID, accountId: Long, invoiceId: Long, paidAt: Instant): Boolean {
        // PostgreSQL атомарно пропускает повторный eventId, даже если два обработчика пишут одновременно.
        return session.createMutationQuery(
            """
            insert into Notification (eventId, accountId, invoiceId, paidAt)
            values (:eventId, :accountId, :invoiceId, :paidAt)
            on conflict (eventId) do nothing
            """.trimIndent()
        ).setParameter("eventId", eventId)
            .setParameter("accountId", accountId)
            .setParameter("invoiceId", invoiceId)
            .setParameter("paidAt", paidAt)
            .executeUpdate() == 1
    }

    fun insertAudit(session: Session, audit: KafkaMessageAudit) {
        session.persist(audit)
    }

    fun findByAccountId(session: Session, accountId: Long): List<Notification> =
        session.createSelectionQuery(
            "from Notification where accountId = :accountId order by paidAt desc, eventId", Notification::class.java
        ).setParameter("accountId", accountId).resultList
}
