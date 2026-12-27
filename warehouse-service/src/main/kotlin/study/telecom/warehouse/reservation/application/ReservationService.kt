package study.telecom.warehouse.reservation.application

import java.util.UUID
import org.hibernate.SessionFactory
import org.springframework.stereotype.Service
import study.telecom.warehouse.device.domain.DeviceType
import study.telecom.warehouse.device.persistence.DeviceRepository
import study.telecom.warehouse.reservation.domain.Reservation
import study.telecom.warehouse.reservation.persistence.ReservationRepository

@Service
class ReservationService(
    private val sessions: SessionFactory,
    private val devices: DeviceRepository,
    private val reservations: ReservationRepository
) {
    fun reserve(requestId: UUID, deviceType: DeviceType): Reservation =
        sessions.fromTransaction { session ->
            reservations.lockRequestId(session, requestId)
            val existing = reservations.findByRequestId(session, requestId)
            if (existing != null) {
                if (existing.device.type != deviceType) {
                    throw ReservationConflictException("Этот requestId уже использован для другого типа устройства")
                }
                return@fromTransaction existing
            }

            val device = devices.findAvailableForUpdate(session, deviceType)
                ?: throw NoDeviceAvailableException(deviceType)
            device.reserve()
            val reservation = Reservation(requestId, device)
            reservations.persist(session, reservation)
            reservation
        }
}
