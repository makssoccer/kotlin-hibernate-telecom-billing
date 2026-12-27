package study.telecom.warehouse.reservation.api

import jakarta.validation.Valid
import java.util.UUID
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import study.telecom.warehouse.device.api.parseDeviceType
import study.telecom.warehouse.reservation.api.dto.ReservationRequest
import study.telecom.warehouse.reservation.api.dto.ReservationResponse
import study.telecom.warehouse.reservation.application.ReservationService

@RestController
@RequestMapping("/api/reservations")
class ReservationController(private val reservations: ReservationService) {
    @PostMapping
    fun reserve(@Valid @RequestBody request: ReservationRequest): ReservationResponse {
        val reservation = reservations.reserve(
            UUID.fromString(requireNotNull(request.requestId)),
            parseDeviceType(request.deviceType)
        )
        return ReservationResponse(
            requireNotNull(reservation.id), reservation.requestId,
            reservation.device.serialNumber, reservation.device.type, reservation.status
        )
    }
}
