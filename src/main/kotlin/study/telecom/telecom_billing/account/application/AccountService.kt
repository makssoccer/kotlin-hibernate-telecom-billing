package study.telecom.telecom_billing.account.application

import java.math.BigDecimal
import org.hibernate.SessionFactory
import org.springframework.stereotype.Service
import study.telecom.telecom_billing.account.application.exception.BillingAccountNotFoundException
import study.telecom.telecom_billing.account.application.exception.DeviceConnectionRequiredException
import study.telecom.telecom_billing.account.domain.BillingAccount
import study.telecom.telecom_billing.account.domain.Invoice
import study.telecom.telecom_billing.account.persistence.BillingAccountRepository
import study.telecom.telecom_billing.packagecatalog.application.exception.TelecomPackageNotFoundException
import study.telecom.telecom_billing.packagecatalog.domain.TelecomPackage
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
            val telecomPackage =
                packages.findByIdForShare(session, packageId) ?: throw TelecomPackageNotFoundException()
            if (active && telecomPackage.requiredDeviceType != null) throw DeviceConnectionRequiredException()
            if (active) account.connectPackage(telecomPackage) else account.disconnectPackage(telecomPackage)
        }

    fun issueInvoiceForPackages(id: Long, packageIds: List<Long>): IssueInvoiceForPackagesResult =
        sessionFactory.fromTransaction { session ->
            val account = accounts.findByIdForUpdate(session, id) ?: throw BillingAccountNotFoundException()
            val requestedIds = packageIds.distinct()
            val packagesById = packages.findByIdsForShare(session, requestedIds).associateBy { it.id }
            val requestedPackages = requestedIds.map { packagesById[it] ?: throw TelecomPackageNotFoundException() }

            val activeIds = account.packages.map { it.id }.toSet()
            val inactivePackages = requestedPackages.filterNot { it.id in activeIds }
            account.requireNoPendingPackagePayments(inactivePackages)
            if (inactivePackages.none { it.monthlyFee.signum() > 0 }) {
                return@fromTransaction activationResult(account, inactivePackages, null)
            }

            val invoice = account.issuePackageInvoice(inactivePackages)
            // Сохраняем квитанцию заранее, чтобы у ожидающих связей был её ID.
            session.flush()
            // Автооплата доступна только в пределах баланса.
            if (account.balance >= invoice.amount) {
                account.payInvoice(invoice)
                return@fromTransaction activationResult(account, inactivePackages, invoice)
            }
            account.awaitPackagePayment(inactivePackages, invoice)
            IssueInvoiceForPackagesResult(emptyList(), invoice, emptyList())
        }

    private fun activationResult(
        account: BillingAccount, packages: List<TelecomPackage>, invoice: Invoice?
    ): IssueInvoiceForPackagesResult {
        val activated = packages.filter(account::connectPackage)
        return IssueInvoiceForPackagesResult(
            activated.map { requireNotNull(it.id) }, invoice, activated.mapNotNull(DeviceOffer::forPackage)
        )
    }
}
