package study.telecom.telecom_billing.packagecatalog.domain

import study.telecom.telecom_billing.packagecatalog.domain.exception.InvalidDeviceTypeException

enum class DeviceType {
    IPTV_STB,
    CABLE_TV_STB,
    SATELLITE_TV_STB,
    TERRESTRIAL_TV_STB;

    companion object {
        fun parse(value: String?): DeviceType =
            entries.firstOrNull { it.name == value }
                ?: throw InvalidDeviceTypeException("Допустимые типы приставок: ${entries.joinToString()}")
    }
}
