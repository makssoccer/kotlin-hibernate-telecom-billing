package study.telecom.telecom_billing.account.persistence

import org.hibernate.Session
import org.springframework.stereotype.Repository
import study.telecom.telecom_billing.account.domain.DeviceConnection

@Repository
class DeviceConnectionRepository {
    fun find(session: Session, accountId: Long, packageId: Long): DeviceConnection? =
        session.createSelectionQuery(
            "from DeviceConnection where accountId = :accountId and packageId = :packageId",
            DeviceConnection::class.java
        ).setParameter("accountId", accountId).setParameter("packageId", packageId).uniqueResult()

    fun existsByAccountId(session: Session, accountId: Long): Boolean =
        session.createSelectionQuery(
            "select c.id from DeviceConnection c where c.accountId = :accountId", Long::class.javaObjectType
        ).setParameter("accountId", accountId)
            .setMaxResults(1)
            .resultList.isNotEmpty()

    fun persist(session: Session, connection: DeviceConnection) = session.persist(connection)
}
