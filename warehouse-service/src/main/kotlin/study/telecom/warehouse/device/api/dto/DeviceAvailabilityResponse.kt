package study.telecom.warehouse.device.api.dto

import study.telecom.warehouse.device.domain.DeviceType

data class DeviceAvailabilityResponse(val deviceType: DeviceType, val availableQuantity: Long)
