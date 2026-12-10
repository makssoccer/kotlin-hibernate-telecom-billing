package study.telecom.telecom_billing.account.api

import java.time.YearMonth
import study.telecom.telecom_billing.account.api.dto.DeviceOfferResponse
import study.telecom.telecom_billing.account.api.dto.InvoiceItemResponse
import study.telecom.telecom_billing.account.api.dto.InvoiceResponse
import study.telecom.telecom_billing.account.application.DeviceOffer
import study.telecom.telecom_billing.account.domain.Invoice

object InvoiceMapper {
    fun toDeviceOfferDto(offer: DeviceOffer) =
        DeviceOfferResponse(offer.packageId, offer.deviceType, "Закажите приставку для этого пакета")

    fun toDto(invoice: Invoice, deviceOffers: List<DeviceOffer> = emptyList()): InvoiceResponse =
        InvoiceResponse(
            id = requireNotNull(invoice.id),
            accountId = requireNotNull(invoice.account.id),
            amount = invoice.amount,
            billingMonth = YearMonth.from(invoice.billingMonth).toString(),
            paid = invoice.paid,
            issuedAt = invoice.issuedAt,
            paidAt = invoice.paidAt,
            items = invoice.items.map { InvoiceItemResponse(it.packageId, it.packageTitle, it.amount) },
            deviceOffers = deviceOffers.map(::toDeviceOfferDto)
        )
}
