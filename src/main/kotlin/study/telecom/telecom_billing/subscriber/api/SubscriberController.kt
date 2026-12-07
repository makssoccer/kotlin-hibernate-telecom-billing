package study.telecom.telecom_billing.subscriber.api

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import study.telecom.telecom_billing.subscriber.api.dto.SubscriberRequest
import study.telecom.telecom_billing.subscriber.api.dto.SubscriberResponse
import study.telecom.telecom_billing.subscriber.application.RegisterSubscriberService
import study.telecom.telecom_billing.support.web.dto.MessageResponse

@RestController
@RequestMapping("/api/subscribers")
class SubscriberController(
    private val subscriberService: RegisterSubscriberService
) {

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    fun findAll(): List<SubscriberResponse> = subscriberService.findAll().map(SubscriberMapper::toDto)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@Valid @RequestBody request: SubscriberRequest): SubscriberResponse {
        val subscriber = SubscriberMapper.toEntity(request)
        return SubscriberMapper.toDto(subscriberService.create(subscriber))
    }

    @PutMapping("/{id}")
    fun update(@PathVariable("id") id: Long, @Valid @RequestBody request: SubscriberRequest): SubscriberResponse {
        val phoneNumber = request.phoneNumber
        if (phoneNumber == null || phoneNumber.isBlank() || phoneNumber.length > 255) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        }
        return SubscriberMapper.toDto(
            subscriberService.update(id, phoneNumber = phoneNumber, lastName = request.lastName, firstName = request.firstName)
        )
    }

    @DeleteMapping("/{id}")
    fun delete(@PathVariable("id") id: Long): MessageResponse =
        if (subscriberService.delete(id)) MessageResponse("Абонент удалён")
        else MessageResponse("Абонент не найден")
}
