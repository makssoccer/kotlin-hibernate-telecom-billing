package study.telecom.telecom_billing.account.api.dto

import jakarta.validation.constraints.NotBlank

data class DeviceConnectionRequest(@field:NotBlank val address: String? = null)
