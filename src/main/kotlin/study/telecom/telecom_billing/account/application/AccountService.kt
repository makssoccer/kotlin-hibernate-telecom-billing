package study.telecom.telecom_billing.account.application

import java.math.BigDecimal
import java.time.YearMonth
import java.time.ZoneOffset
import org.hibernate.SessionFactory
import org.springframework.stereotype.Service
import study.telecom.telecom_billing.account.application.exception.BillingAccountNotFoundException
import study.telecom.telecom_billing.account.domain.BillingAccount
import study.telecom.telecom_billing.account.domain.Invoice
import study.telecom.telecom_billing.account.persistence.BillingAccountRepository
import study.telecom.telecom_billing.packagecatalog.application.exception.TelecomPackageNotFoundException
import study.telecom.telecom_billing.packagecatalog.persistence.TelecomPackageRepository

@Service
class AccountService(
    private val accounts: BillingAccountRepository,
    private val packages: TelecomPackageRepository,
    private val sessionFactory: SessionFactory
) {
    fun changeCreditLimit(id: Long, creditLimit: BigDecimal): BillingAccount =
        sessionFactory.fromTransaction { session ->
            val account = accounts.findByIdForUpdate(session, id) ?: throw BillingAccountNotFoundException()
            account.changeCreditLimit(creditLimit)
            accounts.flushAndRefresh(session, account)
            account
        }

    fun topUp(id: Long, amount: BigDecimal): BillingAccount =
        sessionFactory.fromTransaction { session ->
            val account = accounts.findByIdForUpdate(session, id) ?: throw BillingAccountNotFoundException()
            account.topUp(amount)
            accounts.flushAndRefresh(session, account)
            account
        }

    fun setPackageActive(accountId: Long, packageId: Long, active: Boolean): Unit =
        sessionFactory.inTransaction { session ->
            val account = accounts.findByIdForUpdate(session, accountId) ?: throw BillingAccountNotFoundException()
            val telecomPackage = packages.findById(session, packageId) ?: throw TelecomPackageNotFoundException()
            if (active) account.connectPackage(telecomPackage) else account.disconnectPackage(telecomPackage)
        }

    fun issueInvoiceForPackages(id: Long, packageIds: List<Long>): Invoice? =
        sessionFactory.fromTransaction { session ->
            val account = accounts.findByIdForUpdate(session, id) ?: throw BillingAccountNotFoundException()
            val requestedIds = packageIds.distinct()
            val packagesById = packages.findByIds(session, requestedIds).associateBy { it.id }
            val requestedPackages = requestedIds.map { packagesById[it] ?: throw TelecomPackageNotFoundException() }

            val amount = requestedPackages.sumOf { it.monthlyFee }
            if (amount.signum() > 0) {
                val invoice = account.issueInvoice(amount, YearMonth.now(ZoneOffset.UTC))
                // flush сохраняет квитанцию по каскаду PERSIST до чтения ID.
                session.flush()
                invoice
            } else {
                null
            }
        }
}
