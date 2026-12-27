package study.telecom.telecom_billing.account.application

import study.telecom.telecom_billing.packagecatalog.domain.DeviceType
import study.telecom.telecom_billing.packagecatalog.domain.TelecomPackage

data class DeviceOffer(val packageId: Long, val deviceType: DeviceType) {
    companion object {
        fun forPackage(telecomPackage: TelecomPackage): DeviceOffer? {
            val deviceType = telecomPackage.requiredDeviceType ?: return null
            return DeviceOffer(requireNotNull(telecomPackage.id), deviceType)
        }
    }
}
