package study.telecom.telecom_billing.packagecatalog.api.dto

import java.math.BigDecimal
import study.telecom.telecom_billing.packagecatalog.domain.DeviceType

data class TelecomPackageResponse(val id: Long, val title: String, val monthlyFee: BigDecimal, val requiredDeviceType: DeviceType?)
