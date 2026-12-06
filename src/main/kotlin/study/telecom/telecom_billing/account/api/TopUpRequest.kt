package study.telecom.telecom_billing.account.api

import jakarta.validation.constraints.Positive
import java.math.BigDecimal

data class TopUpRequest(@field:Positive val amount: BigDecimal)
