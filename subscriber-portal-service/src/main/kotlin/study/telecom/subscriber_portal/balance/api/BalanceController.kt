package study.telecom.subscriber_portal.balance.api

import java.math.BigDecimal
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import study.telecom.subscriber_portal.balance.integration.BillingBalanceClient

@RestController
@RequestMapping("/api/portal/accounts/{accountId}/balance")
class BalanceController(private val billing: BillingBalanceClient, private val updates: BalanceUpdates) {
    data class BalanceResponse(val accountId: Long, val balance: BigDecimal)

    @GetMapping
    fun find(@PathVariable("accountId") accountId: Long): BalanceResponse {
        val balance = try {
            billing.findBalance(accountId)
        } catch (_: BillingBalanceClient.Unavailable) {
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Биллинг недоступен")
        } ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Лицевой счёт не найден")
        return BalanceResponse(accountId, balance)
    }

    @GetMapping("/updates", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun subscribe(@PathVariable("accountId") accountId: Long): SseEmitter = updates.subscribe(accountId)
}
