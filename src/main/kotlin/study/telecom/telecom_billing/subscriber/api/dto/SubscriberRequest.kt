package study.telecom.telecom_billing.subscriber.api.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class SubscriberRequest(
    // В первичном конструкторе @field направляет аннотации на JVM-поле, которое проверяет Bean Validation.
    @field:NotBlank
    @field:Size(max = 255)
    val phoneNumber: String,

    @field:NotBlank
    @field:Size(max = 255)
    val lastName: String,

    @field:NotBlank
    @field:Size(max = 255)
    val firstName: String
)
