package study.telecom.warehouse.device.api

import org.springframework.http.HttpStatus
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestControllerAdvice
import study.telecom.warehouse.device.application.DeviceInUseException
import study.telecom.warehouse.device.application.DeviceNotFoundException
import study.telecom.warehouse.device.application.DeviceSerialConflictException
import study.telecom.warehouse.device.domain.DeviceStateConflictException
import study.telecom.warehouse.device.domain.DeviceType
import study.telecom.warehouse.reservation.api.ReservationController
import study.telecom.warehouse.reservation.application.NoDeviceAvailableException
import study.telecom.warehouse.reservation.application.ReservationConflictException

internal class InvalidDeviceTypeException : RuntimeException()

@RestControllerAdvice(assignableTypes = [DeviceController::class, ReservationController::class])
class DeviceExceptionHandler {
    data class MessageResponse(val message: String)

    @ExceptionHandler(MethodArgumentNotValidException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalidDeviceRequest(e: MethodArgumentNotValidException): MessageResponse {
        val message = when (e.bindingResult.getFieldError("serialNumber")?.code) {
            "NotBlank" -> "Укажите серийный номер устройства"
            "Size" -> "Серийный номер должен содержать не более 255 символов"
            else -> if (e.bindingResult.hasFieldErrors("requestId")) {
                "Укажите requestId в формате UUID"
            } else {
                "Проверьте поля устройства"
            }
        }
        return MessageResponse(message)
    }

    @ExceptionHandler(InvalidDeviceTypeException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalidDeviceType() =
        MessageResponse("Укажите допустимый тип устройства: ${DeviceType.entries.joinToString()}")

    @ExceptionHandler(HttpMessageNotReadableException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun unreadableJson() = MessageResponse("Не удалось прочитать JSON запроса")

    @ExceptionHandler(DeviceStateConflictException::class, ReservationConflictException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun conflict(e: RuntimeException) = MessageResponse(requireNotNull(e.message))

    data class ConflictResponse(val code: String, val message: String)

    @ExceptionHandler(NoDeviceAvailableException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun noDeviceAvailable(e: NoDeviceAvailableException) =
        ConflictResponse("NO_DEVICE_AVAILABLE", requireNotNull(e.message))

    @ExceptionHandler(DeviceNotFoundException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun notFound() = MessageResponse("Устройство не найдено")

    @ExceptionHandler(DeviceSerialConflictException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun duplicateSerialNumber() = MessageResponse("Устройство с таким серийным номером уже существует")

    @ExceptionHandler(DeviceInUseException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun deviceInUse() = MessageResponse("Нельзя удалить устройство, на которое ссылается резервирование")
}
