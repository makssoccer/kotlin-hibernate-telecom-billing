package study.telecom.telecom_billing.account.domain

import jakarta.persistence.Access
import jakarta.persistence.AccessType
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.OneToMany
import jakarta.persistence.OneToOne
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.YearMonth
import study.telecom.telecom_billing.account.domain.exception.CreditLimitBelowDebtException
import study.telecom.telecom_billing.account.domain.exception.InsufficientFundsException
import study.telecom.telecom_billing.packagecatalog.domain.TelecomPackage
import study.telecom.telecom_billing.subscriber.domain.Subscriber

@Entity
@Access(AccessType.FIELD)
@Table(name = "billing_account")
// Конструктор без аргументов нужен Hibernate. При обычном создании передаём владельца.
open class BillingAccount protected constructor() {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    open var id: Long? = null

    // Hibernate пишет в приватные поля. Открытые геттеры доступны прокси и не дают менять состояние.
    @field:Column(name = "balance", nullable = false, precision = 19, scale = 2)
    private var currentBalance: BigDecimal = BigDecimal.ZERO

    open val balance: BigDecimal
        get() = currentBalance

    @field:Column(name = "credit_limit", nullable = false, precision = 19, scale = 2)
    private var currentCreditLimit: BigDecimal = BigDecimal.ZERO

    open val creditLimit: BigDecimal
        get() = currentCreditLimit

    @field:OneToOne(optional = false, cascade = [CascadeType.PERSIST])
    @field:JoinColumn(name = "subscriber_id", nullable = false, unique = true)
    private lateinit var accountOwner: Subscriber

    open val subscriber: Subscriber
        get() = accountOwner

    @field:OneToMany(mappedBy = "account", cascade = [CascadeType.PERSIST], orphanRemoval = true)
    private var packageLinks: MutableSet<AccountPackage> = mutableSetOf()

    open val packages: Set<TelecomPackage>
        get() = packageLinks.filter { it.active }.map { it.telecomPackage }.toSet()

    @field:OneToMany(mappedBy = "account", cascade = [CascadeType.PERSIST])
    private var invoiceEntries: MutableList<Invoice> = mutableListOf()

    open val invoices: List<Invoice>
        get() = invoiceEntries.toList()

    constructor(subscriber: Subscriber) : this() {
        this.accountOwner = subscriber
    }

    open fun topUp(amount: BigDecimal) {
        require(amount.signum() > 0) { "Top-up amount must be positive" }
        currentBalance = currentBalance.add(amount)
    }

    open fun changeCreditLimit(limit: BigDecimal) {
        require(limit.signum() >= 0) { "Credit limit must be non-negative" }
        if (currentBalance < limit.negate()) throw CreditLimitBelowDebtException()
        currentCreditLimit = limit
    }

    open fun connectPackage(telecomPackage: TelecomPackage): Boolean {
        val link = findPackageLink(telecomPackage)
            ?: AccountPackage(this, telecomPackage).also { packageLinks.add(it) }
        return link.changeActive(true)
    }

    open fun disconnectPackage(telecomPackage: TelecomPackage): Boolean =
        findPackageLink(telecomPackage)?.changeActive(false) ?: false

    private fun findPackageLink(telecomPackage: TelecomPackage): AccountPackage? =
        packageLinks.firstOrNull { matchesPackage(it.telecomPackage, telecomPackage) }

    private fun matchesPackage(connected: TelecomPackage, candidate: TelecomPackage): Boolean =
        connected === candidate || (candidate.id != null && connected.id == candidate.id)

    open fun issueInvoice(amount: BigDecimal, billingMonth: YearMonth): Invoice {
        val invoice = Invoice(this, amount, billingMonth)
        invoiceEntries.add(invoice)
        return invoice
    }

    open fun payInvoice(invoice: Invoice) {
        require(invoice.account === this) { "Invoice belongs to a different account" }
        if (invoice.paid) return

        val remainingBalance = currentBalance.subtract(invoice.amount)
        if (remainingBalance < currentCreditLimit.negate()) throw InsufficientFundsException()

        currentBalance = remainingBalance
        invoice.markPaid()
    }
}
