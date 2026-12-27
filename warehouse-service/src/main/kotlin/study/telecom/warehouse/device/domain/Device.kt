package study.telecom.warehouse.device.domain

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

@Entity
@Access(AccessType.FIELD)
@Table(name = "devices")
open class Device protected constructor() {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    open var id: Long? = null
        protected set

    @field:Column(name = "serial_number", nullable = false)
    open lateinit var serialNumber: String
        protected set

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false)
    open lateinit var type: DeviceType
        protected set

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false)
    open var status: DeviceStatus = DeviceStatus.AVAILABLE
        protected set

    constructor(serialNumber: String, type: DeviceType) : this() {
        updateDetails(serialNumber, type)
    }

    open fun reserve() {
        if (status != DeviceStatus.AVAILABLE) {
            throw DeviceStateConflictException("Устройство недоступно для резервирования")
        }
        status = DeviceStatus.RESERVED
    }

    open fun updateDetails(serialNumber: String, type: DeviceType) {
        if (status == DeviceStatus.RESERVED && (this.serialNumber != serialNumber || this.type != type)) {
            throw DeviceStateConflictException("Нельзя изменить серийный номер или тип зарезервированного устройства")
        }
        require(serialNumber.isNotBlank() && serialNumber.length <= 255)
        this.serialNumber = serialNumber
        this.type = type
    }
}
