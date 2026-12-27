package study.telecom.api_gateway.configuration

import io.github.resilience4j.circuitbreaker.CircuitBreaker
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig
import java.io.EOFException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.net.http.HttpTimeoutException
import java.nio.channels.UnresolvedAddressException
import java.time.Duration
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.convert.DurationStyle
import org.springframework.cloud.gateway.server.mvc.filter.AfterFilterFunctions.removeResponseHeader
import org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri
import org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions
import org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.function.HandlerFilterFunction
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse

@Configuration(proxyBeanMethods = false)
class BillingRoutes(@Value("\${telecom.gateway.key:}") private val gatewayKey: String) {
    private val gatewayKeyHeader = "X-Gateway-Key"
    private val logger = LoggerFactory.getLogger(BillingRoutes::class.java)

    @Bean
    fun telecomPackages(
        @Value("\${gateway.services.billing.url}") billingUrl: URI,
        @Value("\${gateway.services.billing.circuit-breaker.open-wait}") openWait: String
    ): RouterFunction<ServerResponse> =
        GatewayRouterFunctions.route("telecom-packages")
            .GET("/api/telecom-packages", http())
            .GET("/api/telecom-packages/{id}", http())
            .before(uri(billingUrl))
            .filter(billingCircuitBreaker(DurationStyle.detectAndParse(openWait)))
            // ::transportError передаёт ссылку на метод, как this::transportError в Java.
            // HTTP-статусы и тела от Billing проходят напрямую. onError обрабатывает исключения транспорта.
            .onError(ResourceAccessException::class.java, ::transportError)
            .before(::withGatewayKey)
            .after<ServerResponse, ServerResponse> { request, response ->
                if (response.headers().containsHeader(gatewayKeyHeader)) {
                    removeResponseHeader(gatewayKeyHeader).apply(request, response)
                } else response
            }
            .build()

    private fun withGatewayKey(request: ServerRequest): ServerRequest {
        if (request.method() != HttpMethod.GET) return request

        // При пустой настройке убираем и клиентский заголовок, чтобы Billing отклонил запрос.
        return ServerRequest.from(request).headers { headers ->
            if (gatewayKey.isBlank()) headers.remove(gatewayKeyHeader)
            else headers.set(gatewayKeyHeader, gatewayKey)
        }.build()
    }

    private fun billingCircuitBreaker(openWait: Duration): HandlerFilterFunction<ServerResponse, ServerResponse> {
        val config = CircuitBreakerConfig.custom()
            .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
            .slidingWindowSize(3)
            .minimumNumberOfCalls(3)
            .failureRateThreshold(100f)
            .waitDurationInOpenState(openWait)
            .permittedNumberOfCallsInHalfOpenState(1)
            .recordResult { it is ServerResponse && it.statusCode().is5xxServerError }
            .build()
        val breaker = CircuitBreaker.of("billing", config)
        breaker.eventPublisher.onStateTransition { event ->
            val change = event.stateTransition
            logger.info("Billing circuit breaker: {} -> {}", change.fromState, change.toState)
        }
        // Фильтр видит готовые 503/504 от onError и учитывает 5xx без подмены ответа и второго таймаута.
        return HandlerFilterFunction { request, next ->
            if (!breaker.tryAcquirePermission()) {
                return@HandlerFilterFunction billingUnavailable(request)
            }
            val startedAt = System.nanoTime()
            val response = try {
                next.handle(request)
            } catch (error: Throwable) {
                // Неизвестная ошибка проходит наверх. Освобождаем разрешение, в том числе пробное.
                breaker.releasePermission()
                throw error
            }
            breaker.onResult(System.nanoTime() - startedAt, TimeUnit.NANOSECONDS, response)
            response
        }
    }

    private fun billingUnavailable(request: ServerRequest): ServerResponse =
        errorResponse(HttpStatus.SERVICE_UNAVAILABLE, "Сервис биллинга временно недоступен", request)

    private fun transportError(error: Throwable, request: ServerRequest): ServerResponse {
        val status = transportStatus(error)
        return if (status == HttpStatus.GATEWAY_TIMEOUT) {
            errorResponse(status, "Истекло время ожидания ответа сервиса биллинга", request)
        } else {
            billingUnavailable(request)
        }
    }

    private fun errorResponse(status: HttpStatus, message: String, request: ServerRequest): ServerResponse =
        ServerResponse.status(status)
            .contentType(MediaType.APPLICATION_JSON)
            .body(mapOf("status" to status.value(), "message" to message, "path" to request.path()))

    private fun transportStatus(error: Throwable): HttpStatus {
        var cause = error.cause
        while (cause != null) {
            when (cause) {
                is HttpTimeoutException, is SocketTimeoutException -> return HttpStatus.GATEWAY_TIMEOUT
                is SocketException, is UnknownHostException, is UnresolvedAddressException,
                is EOFException, is SSLException -> return HttpStatus.SERVICE_UNAVAILABLE
            }
            cause = cause.cause
        }
        throw error
    }
}
