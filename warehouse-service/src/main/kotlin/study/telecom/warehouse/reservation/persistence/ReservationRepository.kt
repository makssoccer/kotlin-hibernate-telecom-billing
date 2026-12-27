package study.telecom.warehouse.reservation.persistence

import java.util.UUID
import org.hibernate.Session
import org.springframework.stereotype.Repository
import study.telecom.warehouse.reservation.domain.Reservation
import study.telecom.warehouse.support.persistence.lockTransactionKey

@Repository
class ReservationRepository {
    fun lockRequestId(session: Session, requestId: UUID) =
        session.lockTransactionKey("reservation-request:$requestId")

    fun existsByDeviceId(session: Session, deviceId: Long): Boolean =
        session.createSelectionQuery(
            "select r.id from Reservation r where r.device.id = :deviceId", Long::class.javaObjectType
        ).setParameter("deviceId", deviceId).setMaxResults(1).resultList.isNotEmpty()

    fun findByRequestId(session: Session, requestId: UUID): Reservation? =
        session.createSelectionQuery(
            "select r from Reservation r join fetch r.device where r.requestId = :requestId",
            Reservation::class.java
        ).setParameter("requestId", requestId).uniqueResult()

    fun persist(session: Session, reservation: Reservation) = session.persist(reservation)
}
