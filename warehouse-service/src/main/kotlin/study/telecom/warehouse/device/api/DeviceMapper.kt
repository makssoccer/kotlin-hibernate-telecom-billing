package study.telecom.warehouse.device.api

import study.telecom.warehouse.device.api.dto.DeviceResponse
import study.telecom.warehouse.device.domain.Device

object DeviceMapper {
    fun toDto(device: Device): DeviceResponse =
        DeviceResponse(requireNotNull(device.id), device.serialNumber, device.type, device.status)
}
