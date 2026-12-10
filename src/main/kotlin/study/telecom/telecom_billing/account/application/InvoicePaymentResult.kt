package study.telecom.telecom_billing.account.application

import study.telecom.telecom_billing.account.domain.Invoice

data class InvoicePaymentResult(val invoice: Invoice, val deviceOffers: List<DeviceOffer>)
