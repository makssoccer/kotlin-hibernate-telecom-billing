package study.telecom.warehouse.reservation.api.dto

import java.util.UUID
import study.telecom.warehouse.device.domain.DeviceType
import study.telecom.warehouse.reservation.domain.ReservationStatus

data class ReservationResponse(
    val reservationId: Long,
    val requestId: UUID,
    val serialNumber: String,
    val deviceType: DeviceType,
    val status: ReservationStatus
)
