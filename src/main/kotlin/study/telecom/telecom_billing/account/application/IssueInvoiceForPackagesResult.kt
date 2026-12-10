package study.telecom.telecom_billing.account.application

import study.telecom.telecom_billing.account.domain.Invoice

data class IssueInvoiceForPackagesResult(
    val connectedPackageIds: List<Long>,
    val invoice: Invoice?,
    val deviceOffers: List<DeviceOffer>
)
