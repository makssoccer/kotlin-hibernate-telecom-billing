package study.telecom.telecom_billing.account.application

import java.util.UUID
import study.telecom.telecom_billing.packagecatalog.domain.DeviceType

data class DeviceConnectionResult(
    val requestId: UUID,
    val reservationId: Long,
    val serialNumber: String,
    val deviceType: DeviceType
)
