package study.telecom.warehouse.device.application

import org.hibernate.Session
import org.hibernate.SessionFactory
import org.springframework.stereotype.Service
import study.telecom.warehouse.device.domain.Device
import study.telecom.warehouse.device.domain.DeviceStatus
import study.telecom.warehouse.device.domain.DeviceType
import study.telecom.warehouse.device.persistence.DeviceRepository
import study.telecom.warehouse.reservation.persistence.ReservationRepository

@Service
class DeviceService(
    private val sessions: SessionFactory,
    private val devices: DeviceRepository,
    private val reservations: ReservationRepository
) {
    fun create(serialNumber: String, type: DeviceType): Device =
        sessions.fromTransaction { session ->
            requireAvailableSerial(session, serialNumber)
            Device(serialNumber, type).also { devices.persist(session, it) }
        }

    fun findAll(): List<Device> = sessions.fromTransaction(devices::findAll)

    fun findById(id: Long): Device = sessions.fromTransaction { session ->
        devices.findById(session, id) ?: throw DeviceNotFoundException()
    }

    fun update(id: Long, serialNumber: String, type: DeviceType): Device =
        sessions.fromTransaction { session ->
            val device = devices.findByIdForUpdate(session, id) ?: throw DeviceNotFoundException()
            // Зарезервированное устройство проверяет свой инвариант в updateDetails.
            if (device.status != DeviceStatus.RESERVED && device.serialNumber != serialNumber) {
                requireAvailableSerial(session, serialNumber)
            }
            device.updateDetails(serialNumber, type)
            device
        }

    fun countAvailable(type: DeviceType): Long = sessions.fromTransaction { session ->
        devices.countAvailable(session, type)
    }

    fun delete(id: Long) {
        sessions.inTransaction { session ->
            val device = devices.findByIdForUpdate(session, id) ?: throw DeviceNotFoundException()
            if (reservations.existsByDeviceId(session, id)) throw DeviceInUseException()
            devices.delete(session, device)
        }
    }

    private fun requireAvailableSerial(session: Session, serialNumber: String) {
        devices.lockSerialNumber(session, serialNumber)
        if (devices.existsBySerialNumber(session, serialNumber)) throw DeviceSerialConflictException()
    }
}
