package study.telecom.telecom_billing.account.api

import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull

data class IssueInvoiceForPackagesRequest(@field:NotEmpty val packageIds: List<@NotNull Long>)
