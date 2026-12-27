package study.telecom.telecom_billing.account.integration

import java.net.http.HttpTimeoutException
import java.util.UUID
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.converter.HttpMessageConversionException
import org.springframework.stereotype.Component
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException
import study.telecom.telecom_billing.account.application.exception.WarehouseUnavailableException
import study.telecom.telecom_billing.packagecatalog.domain.DeviceType

@Component
class WarehouseClient(
    builder: RestClient.Builder,
    @Value("\${telecom.warehouse.base-url}") baseUrl: String
) {
    data class Reservation(val id: Long, val serialNumber: String)

    private data class ReserveRequest(val requestId: UUID, val deviceType: DeviceType)

    private class ReserveResponse {
        var reservationId: Long = 0
        var requestId: UUID? = null
        var serialNumber: String? = null
        var deviceType: String? = null
        var status: String? = null
    }

    private class ErrorResponse {
        var code: String? = null
    }

    private val client = builder.baseUrl(baseUrl).build()

    // Только подтверждённая нехватка даёт null. Остальные сбои идут в обработчик 503.
    fun reserve(requestId: UUID, deviceType: DeviceType): Reservation? {
        val response = try {
            client.post().uri("/api/reservations")
                .contentType(MediaType.APPLICATION_JSON)
                .body(ReserveRequest(requestId, deviceType))
                .retrieve().toEntity(ReserveResponse::class.java)
        } catch (e: Exception) {
            when {
                e is RestClientResponseException -> {
                    if (e.statusCode == HttpStatus.CONFLICT && isOutOfStock(e)) return null
                    throw WarehouseUnavailableException("Неожиданный HTTP-статус склада: ${e.statusCode.value()}", e)
                }
                e is ResourceAccessException -> {
                    val reason = if (e.cause is HttpTimeoutException) "Истекло время ожидания склада"
                    else "Сетевая ошибка при обращении к складу"
                    throw WarehouseUnavailableException(reason, e)
                }
                e is RestClientException -> throw WarehouseUnavailableException("Не удалось прочитать ответ склада", e)
                e is HttpMessageConversionException -> throw WarehouseUnavailableException(
                    "Ошибка преобразования JSON при обращении к складу", e
                )
                else -> throw e
            }
        }

        if (response.statusCode != HttpStatus.OK) {
            throw WarehouseUnavailableException("Неожиданный HTTP-статус склада: ${response.statusCode.value()}")
        }
        val body = response.body ?: throw WarehouseUnavailableException("Склад вернул пустой ответ")
        val serial = body.serialNumber
        // Сверяем ответ с отправленным запросом и проверяем, что приставка действительно зарезервирована.
        val problem = when {
            body.reservationId <= 0 -> "Некорректный ID резерва в ответе склада"
            serial.isNullOrBlank() || serial.length > 255 -> "Некорректный серийный номер в ответе склада"
            body.requestId != requestId -> "UUID в ответе склада не совпадает с UUID запроса"
            body.deviceType != deviceType.name -> "Тип приставки в ответе склада не совпадает с запрошенным"
            body.status != "RESERVED" -> "Склад не подтвердил статус RESERVED"
            else -> null
        }
        if (problem != null) throw WarehouseUnavailableException(problem)
        return Reservation(body.reservationId, requireNotNull(serial))
    }

    private fun isOutOfStock(e: RestClientResponseException): Boolean =
        try {
            e.getResponseBodyAs(ErrorResponse::class.java)?.code == "NO_DEVICE_AVAILABLE"
        } catch (e: Exception) {
            when {
                e is RestClientException -> false
                e is HttpMessageConversionException -> false
                else -> throw e
            }
        }
}
