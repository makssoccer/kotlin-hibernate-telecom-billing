package study.telecom.subscriber_portal.notification.integration

import jakarta.persistence.PersistenceException
import java.util.UUID
import org.hibernate.exception.JDBCConnectionException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import study.telecom.subscriber_portal.notification.integration.dto.InvoicePaidResult
import study.telecom.subscriber_portal.notification.integration.dto.ProcessingStatus
import tools.jackson.core.JacksonException

@Component
class InvoicePaidErrorHandler {
    private val logger = LoggerFactory.getLogger(InvoicePaidErrorHandler::class.java)

    fun unreadable(missingField: String? = null, failure: JacksonException? = null): InvoicePaidResult {
        if (missingField != null) {
            return InvoicePaidResult.invalid("Обязательное поле $missingField отсутствует или равно null")
        }

        val message = when (val field = failure?.path?.firstOrNull()?.propertyName) {
            "accountId", "invoiceId" -> "Поле $field должно быть целым числом типа Long"
            "paidAt" -> "Поле paidAt должно содержать дату и время в формате ISO 8601"
            else -> "Ожидается корректный JSON-объект InvoicePaid"
        }
        return InvoicePaidResult.unreadable(message)
    }

    fun processingFailure(eventId: UUID, failure: RuntimeException): InvoicePaidResult {
        logger.error("Could not save invoice paid notification for event {}", eventId, failure)
        val (code, message) = when (failure) {
            is JDBCConnectionException -> "DATABASE_ERROR" to "Нет соединения с базой данных портала"
            is PersistenceException -> "DATABASE_ERROR" to "Не удалось сохранить уведомление в базе данных портала"
            else -> "PROCESSING_ERROR" to "Непредвиденная ошибка при обработке уведомления об оплате"
        }
        return InvoicePaidResult(ProcessingStatus.FAILED, code, message)
    }
}
