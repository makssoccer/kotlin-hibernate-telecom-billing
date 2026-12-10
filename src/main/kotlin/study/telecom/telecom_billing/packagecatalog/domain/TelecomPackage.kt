package study.telecom.telecom_billing.packagecatalog.domain

import jakarta.persistence.Access
import jakarta.persistence.AccessType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import study.telecom.telecom_billing.packagecatalog.domain.exception.InvalidPackageTitleException

@Entity
@Access(AccessType.FIELD)
@Table(name = "telecom_packages")
open class TelecomPackage protected constructor() {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    @field:Column(name = "pkg_id")
    open var id: Long? = null
        protected set

    @field:Column(name = "title", nullable = false)
    private var packageTitle: String = ""

    open val title: String
        get() = packageTitle

    @field:Column(name = "monthly_fee", nullable = false, precision = 19, scale = 2)
    private var currentMonthlyFee: BigDecimal = BigDecimal.ZERO

    open val monthlyFee: BigDecimal
        get() = currentMonthlyFee

    @field:Enumerated(EnumType.STRING)
    @field:Column(name = "required_device_type", updatable = false)
    private var deviceType: DeviceType? = null

    open val requiredDeviceType: DeviceType?
        get() = deviceType

    constructor(title: String, monthlyFee: BigDecimal, requiredDeviceType: DeviceType? = null) : this() {
        this.deviceType = requiredDeviceType
        applyDetails(title, monthlyFee)
    }

    open fun updateDetails(title: String, monthlyFee: BigDecimal) {
        applyDetails(title, monthlyFee)
    }

    private fun applyDetails(title: String, monthlyFee: BigDecimal) {
        if (title.isBlank() || title.codePointCount(0, title.length) > 255) {
            throw InvalidPackageTitleException()
        }
        validateFee(monthlyFee)
        packageTitle = title
        currentMonthlyFee = monthlyFee
    }

    private fun validateFee(monthlyFee: BigDecimal) {
        require(monthlyFee.signum() >= 0) { "Monthly fee must be non-negative" }
    }
}
