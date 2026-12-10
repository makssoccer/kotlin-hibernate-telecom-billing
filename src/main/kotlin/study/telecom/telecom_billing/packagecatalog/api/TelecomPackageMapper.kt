package study.telecom.telecom_billing.packagecatalog.api

import study.telecom.telecom_billing.packagecatalog.api.dto.TelecomPackageRequest
import study.telecom.telecom_billing.packagecatalog.api.dto.TelecomPackageResponse
import study.telecom.telecom_billing.packagecatalog.domain.DeviceType
import study.telecom.telecom_billing.packagecatalog.domain.TelecomPackage

object TelecomPackageMapper {
    fun toEntity(request: TelecomPackageRequest): TelecomPackage =
        TelecomPackage(
            title = request.title,
            monthlyFee = request.monthlyFee,
            requiredDeviceType = request.requiredDeviceType?.let(DeviceType::parse)
        )

    fun toDto(entity: TelecomPackage): TelecomPackageResponse =
        TelecomPackageResponse(
            id = requireNotNull(entity.id), title = entity.title, monthlyFee = entity.monthlyFee,
            requiredDeviceType = entity.requiredDeviceType
        )
}
