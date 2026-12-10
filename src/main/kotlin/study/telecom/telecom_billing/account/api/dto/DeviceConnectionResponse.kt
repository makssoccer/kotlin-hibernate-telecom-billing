package study.telecom.telecom_billing.account.api.dto

import java.util.UUID
import study.telecom.telecom_billing.packagecatalog.domain.DeviceType

data class DeviceConnectionResponse(
    val requestId: UUID,
    val reservationId: Long,
    val serialNumber: String,
    val deviceType: DeviceType,
    val deliveryMessage: String
)
