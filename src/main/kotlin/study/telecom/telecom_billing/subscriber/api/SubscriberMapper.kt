package study.telecom.telecom_billing.subscriber.api

import study.telecom.telecom_billing.subscriber.api.dto.SubscriberRequest
import study.telecom.telecom_billing.subscriber.api.dto.SubscriberResponse
import study.telecom.telecom_billing.subscriber.domain.Subscriber

object SubscriberMapper {
    fun toEntity(request: SubscriberRequest): Subscriber =
        Subscriber(
            phoneNumber = request.phoneNumber.orEmpty(),
            lastName = request.lastName,
            firstName = request.firstName
        )

    fun toEntityOrNull(request: SubscriberRequest?): Subscriber? =
        request?.let(::toEntity)

    fun toDto(entity: Subscriber): SubscriberResponse =
        SubscriberResponse(
            id = entity.id,
            phoneNumber = entity.phoneNumber,
            lastName = entity.lastName,
            firstName = entity.firstName,
            status = entity.status
        )

    fun toDtoOrNull(entity: Subscriber?): SubscriberResponse? =
        entity?.let(::toDto)
}
