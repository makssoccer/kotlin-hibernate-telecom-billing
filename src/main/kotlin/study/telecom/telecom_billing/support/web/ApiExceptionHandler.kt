package study.telecom.telecom_billing.support.web

import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestControllerAdvice
import study.telecom.telecom_billing.account.api.dto.PendingPackagePaymentResponse
import study.telecom.telecom_billing.account.application.exception.AccountHasDeviceConnectionException
import study.telecom.telecom_billing.account.application.exception.BillingAccountNotFoundException
import study.telecom.telecom_billing.account.application.exception.DeviceConnectionRequiredException
import study.telecom.telecom_billing.account.application.exception.DeviceOrderConflictException
import study.telecom.telecom_billing.account.application.exception.WarehouseUnavailableException
import study.telecom.telecom_billing.account.application.exception.InvoiceNotFoundException
import study.telecom.telecom_billing.account.domain.exception.CreditLimitBelowDebtException
import study.telecom.telecom_billing.account.domain.exception.InsufficientFundsException
import study.telecom.telecom_billing.account.domain.exception.PackagePaymentPendingException
import study.telecom.telecom_billing.packagecatalog.application.exception.PackageHasDeviceConnectionException
import study.telecom.telecom_billing.packagecatalog.application.exception.TelecomPackageInUseException
import study.telecom.telecom_billing.packagecatalog.application.exception.TelecomPackageNotFoundException
import study.telecom.telecom_billing.packagecatalog.domain.exception.InvalidDeviceTypeException
import study.telecom.telecom_billing.packagecatalog.domain.exception.InvalidPackageTitleException
import study.telecom.telecom_billing.subscriber.application.exception.InvalidSubscriberPhoneException
import study.telecom.telecom_billing.subscriber.application.exception.SubscriberHasInvoicesException
import study.telecom.telecom_billing.subscriber.application.exception.SubscriberNotFoundException
import study.telecom.telecom_billing.subscriber.application.exception.SubscriberPhoneConflictException
import study.telecom.telecom_billing.support.web.dto.MessageResponse

@RestControllerAdvice
class ApiExceptionHandler {
    private val logger = LoggerFactory.getLogger(ApiExceptionHandler::class.java)

    @ExceptionHandler(InvalidDeviceTypeException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalidDeviceType(e: InvalidDeviceTypeException) = MessageResponse(requireNotNull(e.message))

    @ExceptionHandler(DeviceConnectionRequiredException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun deviceConnectionRequired() = MessageResponse("Подключите пакет с приставкой через выставление квитанции")

    @ExceptionHandler(DeviceOrderConflictException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun deviceOrderConflict(e: DeviceOrderConflictException) = MessageResponse(requireNotNull(e.message))

    @ExceptionHandler(WarehouseUnavailableException::class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    fun warehouseUnavailable(e: WarehouseUnavailableException): MessageResponse {
        // Сообщение причины может содержать URL и тело HTTP. Записываем только наше описание и класс причины.
        logger.warn("Ошибка интеграции со складом: {} ({})", e.message, e.cause?.javaClass?.simpleName ?: "проверка ответа")
        return MessageResponse("Не удалось получить подтверждение от склада. Повторите запрос позже")
    }
    @ExceptionHandler(AccountHasDeviceConnectionException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun accountHasDeviceConnection() = MessageResponse("Нельзя удалить абонента со счётом, пока по нему есть заявка на приставку")

    @ExceptionHandler(PackageHasDeviceConnectionException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun packageHasDeviceConnection() = MessageResponse("Нельзя удалить пакет, по которому есть заявка на приставку")

    @ExceptionHandler(PackagePaymentPendingException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun packagePaymentPending(e: PackagePaymentPendingException) =
        PendingPackagePaymentResponse("Пакет ожидает оплаты квитанции", e.invoiceId)

    @ExceptionHandler(InvoiceNotFoundException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun invoiceNotFound() = MessageResponse("Квитанция для этого счёта не найдена")

    @ExceptionHandler(InsufficientFundsException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun insufficientFunds() = MessageResponse("Недостаточно средств для оплаты квитанции")

    @ExceptionHandler(TelecomPackageNotFoundException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun telecomPackageNotFound() = MessageResponse("Пакет услуг не найден")

    @ExceptionHandler(TelecomPackageInUseException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun telecomPackageInUse() = MessageResponse("Нельзя удалить подключённый пакет услуг")

    @ExceptionHandler(InvalidPackageTitleException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalidTelecomPackageTitle() = MessageResponse("Название пакета должно содержать от 1 до 255 символов")

    @ExceptionHandler(BillingAccountNotFoundException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun billingAccountNotFound() = MessageResponse("Лицевой счёт не найден")

    @ExceptionHandler(CreditLimitBelowDebtException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun creditLimitBelowDebt() = MessageResponse("Кредитный лимит не может быть меньше текущей задолженности")

    @ExceptionHandler(SubscriberNotFoundException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun subscriberNotFound() = Unit

    @ExceptionHandler(InvalidSubscriberPhoneException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalidSubscriberPhone() = MessageResponse("Введите номер телефона в международном формате, например +12025550123")

    @ExceptionHandler(SubscriberPhoneConflictException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun subscriberPhoneConflict() = MessageResponse("Этот номер телефона уже зарегистрирован")

    @ExceptionHandler(SubscriberHasInvoicesException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun subscriberHasInvoices() = MessageResponse("Нельзя удалить абонента, пока у его лицевого счёта есть квитанции")
}
