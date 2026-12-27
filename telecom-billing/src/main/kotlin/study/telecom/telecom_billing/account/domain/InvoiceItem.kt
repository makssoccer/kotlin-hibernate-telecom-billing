package study.telecom.telecom_billing.account.domain

import jakarta.persistence.Access
import jakarta.persistence.AccessType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.math.BigDecimal
import study.telecom.telecom_billing.packagecatalog.domain.TelecomPackage

@Entity
@Access(AccessType.FIELD)
@Table(name = "invoice_items")
open class InvoiceItem protected constructor() {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    private var id: Long? = null

    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "invoice_id", nullable = false, updatable = false)
    private lateinit var invoice: Invoice

    // При FIELD access Hibernate заполняет поля напрямую, даже если setter закрыт.
    @field:Column(name = "package_id", nullable = false, updatable = false)
    private var snapshotPackageId: Long = 0

    @field:Column(name = "package_title", nullable = false, length = 255, updatable = false)
    private var snapshotPackageTitle: String = ""

    @field:Column(name = "amount", nullable = false, precision = 19, scale = 2, updatable = false)
    private var snapshotAmount: BigDecimal = BigDecimal.ZERO

    open val packageId: Long get() = snapshotPackageId
    open val packageTitle: String get() = snapshotPackageTitle
    open val amount: BigDecimal get() = snapshotAmount

    internal constructor(invoice: Invoice, telecomPackage: TelecomPackage) : this() {
        this.invoice = invoice
        this.snapshotPackageId = requireNotNull(telecomPackage.id)
        this.snapshotPackageTitle = telecomPackage.title
        this.snapshotAmount = telecomPackage.monthlyFee
    }
}
