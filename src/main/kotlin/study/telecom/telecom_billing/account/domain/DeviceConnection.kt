package study.telecom.telecom_billing.account.domain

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
import java.util.UUID
import study.telecom.telecom_billing.packagecatalog.domain.DeviceType

@Entity
@Access(AccessType.FIELD)
@Table(name = "device_connections")
open class DeviceConnection protected constructor() {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    private var id: Long? = null

    @field:Column(name = "account_id", nullable = false, updatable = false)
    private var accountId: Long = 0

    @field:Column(name = "package_id", nullable = false, updatable = false)
    private var packageId: Long = 0

    @field:Column(name = "warehouse_request_id", nullable = false, updatable = false)
    private lateinit var requestId: UUID
    open val warehouseRequestId: UUID get() = requestId

    @field:Enumerated(EnumType.STRING)
    @field:Column(name = "device_type", nullable = false, updatable = false)
    private lateinit var selectedDeviceType: DeviceType
    open val deviceType: DeviceType get() = selectedDeviceType

    @field:Column(name = "warehouse_reservation_id")
    private var reservationId: Long? = null
    open val warehouseReservationId: Long? get() = reservationId

    @field:Column(name = "serial_number")
    private var reservedSerialNumber: String? = null
    open val serialNumber: String? get() = reservedSerialNumber

    constructor(accountId: Long, packageId: Long, deviceType: DeviceType) : this() {
        this.accountId = accountId
        this.packageId = packageId
        this.requestId = UUID.randomUUID()
        this.selectedDeviceType = deviceType
    }

    open fun recordReservation(reservationId: Long, serialNumber: String) {
        check(this.reservationId == null) { "Device reservation already recorded" }
        this.reservationId = reservationId
        this.reservedSerialNumber = serialNumber
    }
}
