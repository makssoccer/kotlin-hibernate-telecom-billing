package study.telecom.subscriber_portal.notification.domain

import jakarta.persistence.Access
import jakarta.persistence.AccessType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Access(AccessType.FIELD)
@Table(name = "notifications")
open class Notification protected constructor() {
    // UUID приходит из события. Hibernate заполняет поля напрямую.
    @field:Id
    @field:Column(name = "event_id", nullable = false)
    open lateinit var eventId: UUID
        protected set

    @field:Column(name = "account_id", nullable = false)
    open var accountId: Long = 0
        protected set

    @field:Column(name = "invoice_id", nullable = false)
    open var invoiceId: Long = 0
        protected set

    @field:Column(name = "paid_at", nullable = false)
    open lateinit var paidAt: Instant
        protected set
}
