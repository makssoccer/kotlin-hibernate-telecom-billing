package study.telecom.warehouse.device.api

import study.telecom.warehouse.device.domain.DeviceType

internal fun parseDeviceType(type: String?): DeviceType =
    DeviceType.entries.firstOrNull { it.name == type } ?: throw InvalidDeviceTypeException()
