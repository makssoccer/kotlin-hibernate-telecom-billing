package study.telecom.telecom_billing.subscriber.application.exception

class SubscriberHasInvoicesException(cause: Throwable) : RuntimeException("Subscriber's billing account has invoices", cause)
