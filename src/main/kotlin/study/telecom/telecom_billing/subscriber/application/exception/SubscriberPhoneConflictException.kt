package study.telecom.telecom_billing.subscriber.application.exception

class SubscriberPhoneConflictException(cause: Throwable? = null) : RuntimeException("Phone number is already registered", cause)
