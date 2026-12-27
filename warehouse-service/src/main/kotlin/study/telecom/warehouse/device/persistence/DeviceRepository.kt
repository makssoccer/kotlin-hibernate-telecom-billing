package study.telecom.warehouse.device.persistence

import jakarta.persistence.LockModeType
import org.hibernate.Session
import org.hibernate.LockMode
import org.springframework.stereotype.Repository
import study.telecom.warehouse.device.domain.Device
import study.telecom.warehouse.device.domain.DeviceStatus
import study.telecom.warehouse.device.domain.DeviceType
import study.telecom.warehouse.support.persistence.lockTransactionKey

@Repository
class DeviceRepository {
    fun lockSerialNumber(session: Session, serialNumber: String) =
        session.lockTransactionKey("device-serial:$serialNumber")

    fun existsBySerialNumber(session: Session, serialNumber: String): Boolean =
        session.createSelectionQuery(
            "select d.id from Device d where d.serialNumber = :serialNumber", Long::class.javaObjectType
        ).setParameter("serialNumber", serialNumber).setMaxResults(1).resultList.isNotEmpty()

    fun persist(session: Session, device: Device) = session.persist(device)

    fun findAll(session: Session): List<Device> =
        session.createSelectionQuery("from Device order by id", Device::class.java).resultList

    fun findById(session: Session, id: Long): Device? = session.find(Device::class.java, id)

    fun findByIdForUpdate(session: Session, id: Long): Device? =
        session.find(Device::class.java, id, LockMode.PESSIMISTIC_WRITE)

    fun countAvailable(session: Session, type: DeviceType): Long =
        session.createSelectionQuery(
            "select count(d) from Device d where d.type = :type and d.status = :status", Long::class.javaObjectType
        ).setParameter("type", type)
            .setParameter("status", DeviceStatus.AVAILABLE)
            .singleResult

    fun findAvailableForUpdate(session: Session, type: DeviceType): Device? =
        session.createSelectionQuery(
            "from Device d where d.type = :type and d.status = :status order by d.id", Device::class.java
        ).setParameter("type", type)
            .setParameter("status", DeviceStatus.AVAILABLE)
            .setMaxResults(1)
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .uniqueResult()

    fun delete(session: Session, device: Device) = session.remove(device)
}
