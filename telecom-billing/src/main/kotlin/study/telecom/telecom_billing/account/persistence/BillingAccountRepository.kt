package study.telecom.telecom_billing.account.persistence

import jakarta.persistence.LockModeType
import org.hibernate.Session
import org.springframework.stereotype.Repository
import study.telecom.telecom_billing.account.domain.BillingAccount

@Repository
class BillingAccountRepository {
    fun findById(session: Session, id: Long): BillingAccount? = session.find(BillingAccount::class.java, id)

    fun findByIdForUpdate(session: Session, id: Long): BillingAccount? =
        session.find(BillingAccount::class.java, id, LockModeType.PESSIMISTIC_WRITE)

    fun persist(session: Session, account: BillingAccount) {
        session.persist(account)
    }

    fun flushAndRefresh(session: Session, account: BillingAccount) {
        // flush записывает изменения управляемого счёта, refresh читает значения PostgreSQL.
        session.flush()
        session.refresh(account)
    }

    fun findBySubscriberIdForUpdate(session: Session, subscriberId: Long): BillingAccount? =
        session.createSelectionQuery(
            "from BillingAccount where accountOwner.id = :subscriberId", BillingAccount::class.java
        ).setParameter("subscriberId", subscriberId)
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .uniqueResult()

    fun remove(session: Session, account: BillingAccount) {
        session.remove(account)
    }
}
