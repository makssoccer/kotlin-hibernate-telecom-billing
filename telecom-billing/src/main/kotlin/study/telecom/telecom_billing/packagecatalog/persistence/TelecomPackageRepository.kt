package study.telecom.telecom_billing.packagecatalog.persistence

import jakarta.persistence.LockModeType
import org.hibernate.Session
import org.springframework.stereotype.Repository
import study.telecom.telecom_billing.packagecatalog.domain.TelecomPackage

@Repository
class TelecomPackageRepository {
    fun findAll(session: Session): List<TelecomPackage> =
        session.createSelectionQuery("from TelecomPackage", TelecomPackage::class.java).resultList

    fun findById(session: Session, id: Long): TelecomPackage? =
        session.find(TelecomPackage::class.java, id)

    fun findByIdForShare(session: Session, id: Long): TelecomPackage? =
        session.find(TelecomPackage::class.java, id, LockModeType.PESSIMISTIC_READ)

    fun findByIdsForShare(session: Session, ids: Collection<Long>): List<TelecomPackage> =
        session.createSelectionQuery("from TelecomPackage where id in :ids order by id", TelecomPackage::class.java)
            .setParameterList("ids", ids)
            .setLockMode(LockModeType.PESSIMISTIC_READ)
            .resultList

    fun findByIdForUpdate(session: Session, id: Long): TelecomPackage? =
        session.find(TelecomPackage::class.java, id, LockModeType.PESSIMISTIC_WRITE)

    fun hasAccountLinks(session: Session, id: Long): Boolean =
        session.createSelectionQuery(
            "select ap.telecomPackage.id from AccountPackage ap where ap.telecomPackage.id = :id",
            Long::class.javaObjectType
        ).setParameter("id", id).setMaxResults(1).resultList.isNotEmpty()

    fun hasDeviceOrders(session: Session, id: Long): Boolean =
        session.createSelectionQuery(
            "select c.id from DeviceConnection c where c.packageId = :id", Long::class.javaObjectType
        ).setParameter("id", id).setMaxResults(1).resultList.isNotEmpty()

    fun persist(session: Session, telecomPackage: TelecomPackage) {
        session.persist(telecomPackage)
    }

    fun deleteById(session: Session, id: Long): Int =
        session.createMutationQuery("delete from TelecomPackage where id = :id")
            .setParameter("id", id)
            .executeUpdate()
}
