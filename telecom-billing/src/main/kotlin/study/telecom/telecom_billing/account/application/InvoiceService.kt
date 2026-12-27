package study.telecom.telecom_billing.account.application

import org.hibernate.SessionFactory
import org.springframework.stereotype.Service
import study.telecom.telecom_billing.account.application.exception.BillingAccountNotFoundException
import study.telecom.telecom_billing.account.application.exception.InvoiceNotFoundException
import study.telecom.telecom_billing.account.domain.Invoice
import study.telecom.telecom_billing.account.persistence.BillingAccountRepository
import study.telecom.telecom_billing.account.persistence.OutboxRepository
import study.telecom.telecom_billing.account.persistence.InvoiceRepository

@Service
class InvoiceService(
    private val accounts: BillingAccountRepository,
    private val invoices: InvoiceRepository,
    private val outbox: OutboxRepository,
    private val sessionFactory: SessionFactory
) {
    fun findById(accountId: Long, invoiceId: Long): Invoice =
        sessionFactory.fromTransaction { session ->
            invoices.findByAccountAndId(session, accountId, invoiceId) ?: throw InvoiceNotFoundException()
        }

    fun pay(accountId: Long, invoiceId: Long): InvoicePaymentResult =
        sessionFactory.fromTransaction { session ->
            val account = accounts.findByIdForUpdate(session, accountId) ?: throw BillingAccountNotFoundException()
            val invoice = invoices.findByAccountAndId(session, accountId, invoiceId) ?: throw InvoiceNotFoundException()
            val wasPaid = invoice.paid
            val activated = account.payInvoice(invoice)
            if (!wasPaid) outbox.append(session, invoice)
            InvoicePaymentResult(invoice, activated.mapNotNull(DeviceOffer::forPackage))
        }
}
