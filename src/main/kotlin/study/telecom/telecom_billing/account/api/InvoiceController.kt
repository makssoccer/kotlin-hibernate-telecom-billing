package study.telecom.telecom_billing.account.api

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import study.telecom.telecom_billing.account.api.dto.InvoiceResponse
import study.telecom.telecom_billing.account.application.InvoiceService

@RestController
@RequestMapping("/api/billing-accounts/{accountId}/invoices")
class InvoiceController(private val invoices: InvoiceService) {
    @GetMapping("/{invoiceId}")
    fun findById(@PathVariable("accountId") accountId: Long, @PathVariable("invoiceId") invoiceId: Long): InvoiceResponse =
        InvoiceMapper.toDto(invoices.findById(accountId, invoiceId))

    @PostMapping("/{invoiceId}/pay")
    fun pay(@PathVariable("accountId") accountId: Long, @PathVariable("invoiceId") invoiceId: Long): InvoiceResponse {
        val result = invoices.pay(accountId, invoiceId)
        return InvoiceMapper.toDto(result.invoice, result.deviceOffers)
    }
}
