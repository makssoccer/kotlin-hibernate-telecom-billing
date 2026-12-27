package study.telecom.warehouse.reservation.domain

import jakarta.persistence.Access
import jakarta.persistence.AccessType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID
import study.telecom.warehouse.device.domain.Device

@Entity
@Access(AccessType.FIELD)
@Table(name = "reservations")
open class Reservation protected constructor() {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    open var id: Long? = null
        protected set

    @field:Column(name = "request_id", nullable = false, updatable = false)
    open lateinit var requestId: UUID
        protected set

    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "device_id", nullable = false, updatable = false)
    open lateinit var device: Device
        protected set

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false)
    open var status: ReservationStatus = ReservationStatus.RESERVED
        protected set

    @field:Column(name = "reserved_at", nullable = false, updatable = false)
    open lateinit var reservedAt: Instant
        protected set

    @field:Column(name = "issued_at")
    open var issuedAt: Instant? = null
        protected set

    constructor(requestId: UUID, device: Device) : this() {
        this.requestId = requestId
        this.device = device
        this.reservedAt = Instant.now()
    }
}
