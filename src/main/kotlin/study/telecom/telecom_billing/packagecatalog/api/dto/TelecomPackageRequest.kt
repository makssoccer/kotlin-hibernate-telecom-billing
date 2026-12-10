package study.telecom.telecom_billing.packagecatalog.api.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.PositiveOrZero
import org.hibernate.validator.constraints.CodePointLength
import java.math.BigDecimal

data class TelecomPackageRequest(
    @field:NotBlank
    // CodePointLength считает Unicode-символы, включая символы из двух элементов UTF-16.
    @field:CodePointLength(max = 255)
    val title: String,

    @field:PositiveOrZero
    val monthlyFee: BigDecimal,
    val requiredDeviceType: String? = null
)
