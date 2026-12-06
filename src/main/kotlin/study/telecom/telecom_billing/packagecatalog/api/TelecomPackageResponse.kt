package study.telecom.telecom_billing.packagecatalog.api

import java.math.BigDecimal

data class TelecomPackageResponse(val id: Long, val title: String, val monthlyFee: BigDecimal)
