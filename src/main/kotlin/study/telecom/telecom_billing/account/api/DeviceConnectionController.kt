package study.telecom.telecom_billing.account.api

import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import study.telecom.telecom_billing.account.api.dto.DeviceConnectionRequest
import study.telecom.telecom_billing.account.api.dto.DeviceConnectionResponse
import study.telecom.telecom_billing.account.application.DeviceConnectionService

@RestController
@RequestMapping("/api/billing-accounts/{accountId}/packages/{packageId}/device-orders")
class DeviceConnectionController(private val connections: DeviceConnectionService) {
    @PostMapping
    fun order(
        @PathVariable("accountId") accountId: Long,
        @PathVariable("packageId") packageId: Long,
        @Valid @RequestBody request: DeviceConnectionRequest
    ): DeviceConnectionResponse {
        // Адрес проверяется на входе и дальше не передаётся, пока доставка представлена заглушкой.
        val result = connections.order(accountId, packageId)
        return DeviceConnectionResponse(
            result.requestId, result.reservationId, result.serialNumber, result.deviceType,
            "Приставка зарезервирована. Доставка пока не оформляется"
        )
    }
}
