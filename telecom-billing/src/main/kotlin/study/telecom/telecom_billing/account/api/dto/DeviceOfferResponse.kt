package study.telecom.telecom_billing.account.api.dto

import study.telecom.telecom_billing.packagecatalog.domain.DeviceType

data class DeviceOfferResponse(val packageId: Long, val deviceType: DeviceType, val message: String)
