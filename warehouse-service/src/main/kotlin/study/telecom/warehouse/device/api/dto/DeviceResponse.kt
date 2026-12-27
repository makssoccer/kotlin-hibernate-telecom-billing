package study.telecom.warehouse.device.api.dto

import study.telecom.warehouse.device.domain.DeviceStatus
import study.telecom.warehouse.device.domain.DeviceType

data class DeviceResponse(val id: Long, val serialNumber: String, val type: DeviceType, val status: DeviceStatus)
