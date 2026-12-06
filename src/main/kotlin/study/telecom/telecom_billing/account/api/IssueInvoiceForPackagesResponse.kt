package study.telecom.telecom_billing.account.api

data class IssueInvoiceForPackagesResponse(val connectedPackageIds: List<Long>, val invoice: InvoiceResponse?)
