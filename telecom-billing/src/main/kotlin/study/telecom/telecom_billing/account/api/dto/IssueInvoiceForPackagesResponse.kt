package study.telecom.telecom_billing.account.api.dto

data class IssueInvoiceForPackagesResponse(
    val connectedPackageIds: List<Long>,
    val invoice: InvoiceResponse?,
    val deviceOffers: List<DeviceOfferResponse>
)
