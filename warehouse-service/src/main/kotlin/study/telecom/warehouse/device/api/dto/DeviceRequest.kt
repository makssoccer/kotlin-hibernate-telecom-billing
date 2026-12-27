package study.telecom.warehouse.device.api.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size


data class DeviceRequest(
    @field:NotBlank @field:Size(max = 255) val serialNumber: String? = null,
    val type: String? = null
)
