package study.telecom.telecom_billing.packagecatalog.api.dto

import java.math.BigDecimal

data class TelecomPackageResponse(val id: Long, val title: String, val monthlyFee: BigDecimal)
