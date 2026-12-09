package study.telecom.telecom_billing.account.persistence

import org.hibernate.Session
import org.springframework.stereotype.Repository
import study.telecom.telecom_billing.account.domain.Invoice

@Repository
class InvoiceRepository {
    fun findByAccountAndId(session: Session, accountId: Long, invoiceId: Long): Invoice? =
        session.createSelectionQuery(
            // Загружаем позиции в Session: маппер ответа вызывается уже после транзакции.
            """
                select i from Invoice i
                join fetch i.account
                left join fetch i.itemEntries
                where i.account.id = :accountId and i.id = :invoiceId
            """.trimIndent(), Invoice::class.java
        ).setParameter("accountId", accountId).setParameter("invoiceId", invoiceId).uniqueResult()
}
