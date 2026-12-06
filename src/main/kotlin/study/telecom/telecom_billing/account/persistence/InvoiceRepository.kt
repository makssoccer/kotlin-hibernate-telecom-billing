package study.telecom.telecom_billing.account.persistence

import org.hibernate.Session
import org.springframework.stereotype.Repository
import study.telecom.telecom_billing.account.domain.Invoice

@Repository
class InvoiceRepository {
    fun findByAccountAndId(session: Session, accountId: Long, invoiceId: Long): Invoice? =
        session.createSelectionQuery(
            "from Invoice where account.id = :accountId and id = :invoiceId", Invoice::class.java
        ).setParameter("accountId", accountId).setParameter("invoiceId", invoiceId).uniqueResult()
}
