package study.telecom.telecom_billing.account.api

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import study.telecom.telecom_billing.account.api.dto.AccountPackageActivationRequest
import study.telecom.telecom_billing.account.api.dto.AccountPackageActivationResponse
import study.telecom.telecom_billing.account.api.dto.BillingAccountResponse
import study.telecom.telecom_billing.account.api.dto.BalanceResponse
import study.telecom.telecom_billing.account.api.dto.CreditLimitRequest
import study.telecom.telecom_billing.account.api.dto.IssueInvoiceForPackagesRequest
import study.telecom.telecom_billing.account.api.dto.IssueInvoiceForPackagesResponse
import study.telecom.telecom_billing.account.api.dto.TopUpRequest
import study.telecom.telecom_billing.account.application.AccountService

@RestController
@RequestMapping("/api/billing-accounts")
class AccountController(private val accountService: AccountService) {
    @PutMapping("/{id}")
    fun update(@PathVariable("id") id: Long, @Valid @RequestBody request: CreditLimitRequest): BillingAccountResponse =
        BillingAccountMapper.toDto(accountService.changeCreditLimit(id, request.creditLimit))

    @GetMapping("/{accountId}/balance")
    fun getBalance(@PathVariable("accountId") accountId: Long): BalanceResponse =
        BalanceResponse(accountId, accountService.findBalance(accountId))

    @PostMapping("/{id}/top-up")
    fun topUp(@PathVariable("id") id: Long, @Valid @RequestBody request: TopUpRequest): BillingAccountResponse =
        BillingAccountMapper.toDto(accountService.topUp(id, request.amount))

    // логика Админа или удалить
    @PutMapping("/{accountId}/packages/{packageId}")
    fun setPackageActive(
        @PathVariable("accountId") accountId: Long,
        @PathVariable("packageId") packageId: Long,
        @Valid @RequestBody request: AccountPackageActivationRequest
    ): AccountPackageActivationResponse {
        val active = requireNotNull(request.active)
        accountService.setPackageActive(accountId, packageId, active)
        return AccountPackageActivationResponse(accountId, packageId, active)
    }

    @PostMapping("/{accountId}/package-invoices")
    fun issueInvoiceForPackages(
        @PathVariable("accountId") accountId: Long,
        @Valid @RequestBody request: IssueInvoiceForPackagesRequest
    ): ResponseEntity<IssueInvoiceForPackagesResponse> {
        val result = accountService.issueInvoiceForPackages(accountId, request.packageIds)
        val status = if (result.invoice == null) HttpStatus.OK else HttpStatus.CREATED
        val response = IssueInvoiceForPackagesResponse(
            result.connectedPackageIds, result.invoice?.let { InvoiceMapper.toDto(it) },
            result.deviceOffers.map(InvoiceMapper::toDeviceOfferDto)
        )
        return ResponseEntity.status(status).body(response)
    }

}
