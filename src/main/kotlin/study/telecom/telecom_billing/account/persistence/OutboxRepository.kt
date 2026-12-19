package study.telecom.telecom_billing.account.persistence

import java.time.Instant
import java.util.UUID
import org.hibernate.LockMode
import org.hibernate.Locking
import org.hibernate.Session
import org.springframework.stereotype.Repository
import study.telecom.telecom_billing.account.domain.Invoice
import tools.jackson.databind.json.JsonMapper

@Repository
class OutboxRepository(private val json: JsonMapper) {
    private data class InvoicePaid(val accountId: Long, val invoiceId: Long, val paidAt: Instant)

    // Используем ту же Session оплаты: InvoicePaid сохраняется вместе с оплатой.
    fun append(session: Session, invoice: Invoice) {
        check(invoice.paid)
        val event = InvoicePaid(
            requireNotNull(invoice.account.id),
            requireNotNull(invoice.id), requireNotNull(invoice.paidAt)
        )
        session.persist(OutboxEvent(UUID.randomUUID(), event.accountId, event.invoiceId, json.writeValueAsString(event), event.paidAt))
    }

    fun findReadyForUpdate(session: Session, limit: Int, now: Instant): List<OutboxEvent> =
        session.createSelectionQuery(
            """
            from OutboxEvent
            where status = :newStatus
                or (status in :retryStatuses and (nextAttemptAt is null or nextAttemptAt <= :now))
            order by createdAt, eventId
            """.trimIndent(),
            OutboxEvent::class.java
        ).setParameter("newStatus", OutboxStatus.NEW)
            .setParameterList("retryStatuses", listOf(OutboxStatus.FAILED, OutboxStatus.PROCESSING))
            .setParameter("now", now)
            .setMaxResults(limit)
            // Заблокированные другим планировщиком строки пропускаются в том же SELECT.
            // FOR UPDATE SKIP LOCKED
            .setHibernateLockMode(LockMode.UPGRADE_SKIPLOCKED)
            // сразу блокирует полученные строки
            .setFollowOnStrategy(Locking.FollowOn.DISALLOW)
            .resultList

    fun findForUpdate(session: Session, eventId: UUID): OutboxEvent? =
        session.find(OutboxEvent::class.java, eventId, LockMode.PESSIMISTIC_WRITE)
}
