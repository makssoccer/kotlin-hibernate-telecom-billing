package study.telecom.telecom_billing.subscriber.application

class SubscriberNotFoundException : RuntimeException("Subscriber does not exist")

class SubscriberPhoneConflictException(cause: Throwable? = null) : RuntimeException("Phone number is already registered", cause)

class SubscriberHasInvoicesException(cause: Throwable) : RuntimeException("Subscriber's billing account has invoices", cause)
