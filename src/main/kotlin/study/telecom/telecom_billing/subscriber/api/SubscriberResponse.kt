package study.telecom.telecom_billing.subscriber.api

data class SubscriberResponse(
    val id: Long?,
    val phoneNumber: String,
    val lastName: String,
    val firstName: String,
    val status: String?
)
