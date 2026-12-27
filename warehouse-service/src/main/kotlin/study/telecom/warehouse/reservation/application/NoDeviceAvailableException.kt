package study.telecom.warehouse.reservation.application

import study.telecom.warehouse.device.domain.DeviceType

class NoDeviceAvailableException(deviceType: DeviceType) :
    RuntimeException("Нет доступных устройств типа ${deviceType.name}")
