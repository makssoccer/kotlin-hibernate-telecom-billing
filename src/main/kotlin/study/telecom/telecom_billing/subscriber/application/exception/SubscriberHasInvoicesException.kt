package study.telecom.telecom_billing.subscriber.application.exception

class SubscriberHasInvoicesException(cause: Throwable? = null) : RuntimeException("Subscriber's billing account has invoices", cause)
