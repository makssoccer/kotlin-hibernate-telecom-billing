package study.telecom.telecom_billing.packagecatalog.persistence

import org.hibernate.Session
import org.springframework.stereotype.Repository
import study.telecom.telecom_billing.packagecatalog.domain.TelecomPackage

@Repository
class TelecomPackageRepository {
    fun findAll(session: Session): List<TelecomPackage> =
        session.createSelectionQuery("from TelecomPackage", TelecomPackage::class.java).resultList

    fun findById(session: Session, id: Long): TelecomPackage? =
        session.find(TelecomPackage::class.java, id)

    fun findByIds(session: Session, ids: Collection<Long>): List<TelecomPackage> =
        session.createSelectionQuery("from TelecomPackage where id in :ids", TelecomPackage::class.java)
            .setParameterList("ids", ids)
            .resultList

    fun persist(session: Session, telecomPackage: TelecomPackage) {
        session.persist(telecomPackage)
    }

    fun deleteById(session: Session, id: Long): Int =
        session.createMutationQuery("delete from TelecomPackage where id = :id")
            .setParameter("id", id)
            .executeUpdate()
}
