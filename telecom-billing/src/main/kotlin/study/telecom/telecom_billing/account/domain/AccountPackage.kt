package study.telecom.telecom_billing.account.domain

import jakarta.persistence.Access
import jakarta.persistence.AccessType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import study.telecom.telecom_billing.account.domain.exception.PackagePaymentPendingException
import study.telecom.telecom_billing.packagecatalog.domain.TelecomPackage
import java.io.Serializable
import java.time.OffsetDateTime
import java.time.ZoneOffset

@Entity
@Access(AccessType.FIELD)
@Table(name = "account_packages")
@IdClass(AccountPackageId::class)
open class AccountPackage protected constructor() {
    @field:Id
    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "account_id", nullable = false)
    protected lateinit var account: BillingAccount

    @field:Id
    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "pkg_id", nullable = false)
    open lateinit var telecomPackage: TelecomPackage
        protected set

    @field:Column(name = "activated_at")
    open var activatedAt: OffsetDateTime? = null
        protected set

    @field:Column(name = "active", nullable = false)
    open var active: Boolean = false
        protected set

    @field:ManyToOne(fetch = FetchType.LAZY)
    @field:JoinColumn(name = "pending_invoice_id")
    private var pendingInvoice: Invoice? = null

    internal constructor(account: BillingAccount, telecomPackage: TelecomPackage) : this() {
        this.account = account
        this.telecomPackage = telecomPackage
    }

    internal open fun changeActive(active: Boolean): Boolean {
        if (this.active == active) return false
        if (active) requireNoPendingPayment()
        this.activatedAt = OffsetDateTime.now(ZoneOffset.UTC)
        this.active = active
        return true
    }

    internal open fun requireNoPendingPayment() {
        pendingInvoice?.let { throw PackagePaymentPendingException(requireNotNull(it.id)) }
    }

    internal open fun awaitPayment(invoice: Invoice) {
        check(!active && !invoice.paid && invoice.account === account)
        requireNotNull(invoice.id)
        requireNoPendingPayment()
        pendingInvoice = invoice
    }

    internal open fun activateAfterPayment(invoiceId: Long): Boolean {
        // Без ожидаемой квитанции ?.id даёт null. При null или другом ID выходим без изменений.
        if (pendingInvoice?.id != invoiceId) return false
        // Сначала снимаем ожидание оплаты: changeActive(true) проверяет, что его больше нет.
        pendingInvoice = null
        return changeActive(true)
    }
}

// Имена совпадают со связями, а типы — с ID связанных сущностей.
data class AccountPackageId(var account: Long? = null, var telecomPackage: Long? = null)
