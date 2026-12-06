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
import java.time.LocalDate
import java.time.YearMonth

@Entity
@Access(AccessType.FIELD)
@Table(name = "invoices")
open class Invoice protected constructor() {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    @field:Column(name = "invoice_id")
    open var id: Long? = null

    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "account_id", nullable = false)
    open lateinit var account: BillingAccount
        protected set

    @field:Column(name = "amount", nullable = false, precision = 19, scale = 2, updatable = false)
    private var issuedAmount: BigDecimal = BigDecimal.ZERO

    open val amount: BigDecimal
        get() = issuedAmount

    @field:Column(name = "billing_month", nullable = false)
    open lateinit var billingMonth: LocalDate
        protected set

    @field:Column(name = "is_paid", nullable = false)
    open var paid: Boolean = false
        protected set(value){
            check(!field || value) { "A paid invoice cannot become unpaid" }
            field = value
        }

    // internal ограничивает вызовы из Kotlin-кода границами модуля, поэтому проверка нужна и здесь.
    internal constructor(account: BillingAccount, amount: BigDecimal, billingMonth: YearMonth) : this() {
        require(amount.signum() > 0) { "Invoice amount must be positive" }

        this.account = account
        this.issuedAmount = amount
        this.billingMonth = billingMonth.atDay(1)
    }

    internal open fun markPaid() {
        paid = true
    }
}
