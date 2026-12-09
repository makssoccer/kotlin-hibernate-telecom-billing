package study.telecom.telecom_billing.account.domain.exception

class PackagePaymentPendingException(val invoiceId: Long) : IllegalStateException("Package is awaiting invoice payment")
