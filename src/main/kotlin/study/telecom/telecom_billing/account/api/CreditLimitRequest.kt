package study.telecom.telecom_billing.account.api

import jakarta.validation.constraints.PositiveOrZero
import java.math.BigDecimal

data class CreditLimitRequest(@field:PositiveOrZero val creditLimit: BigDecimal)
