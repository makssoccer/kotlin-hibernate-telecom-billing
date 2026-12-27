package study.telecom.subscriber_portal.balance.api

import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import study.telecom.subscriber_portal.balance.application.BalanceRefreshRequested

@Component
class BalanceUpdates {
    private val connections = ConcurrentHashMap<Long, MutableSet<SseEmitter>>()

    fun subscribe(accountId: Long): SseEmitter {
        val emitter = SseEmitter(30 * 60 * 1000L)
        emitter.onCompletion { remove(accountId, emitter) }
        emitter.onError { remove(accountId, emitter) }
        emitter.onTimeout {
            remove(accountId, emitter)
            emitter.complete()
        }
        connections.compute(accountId) { _, existing ->
            (existing ?: ConcurrentHashMap.newKeySet()).apply { add(emitter) }
        }
        send(accountId, emitter, "ready")
        return emitter
    }

    @EventListener
    fun refresh(event: BalanceRefreshRequested) {
        val accountId = event.accountId
        connections[accountId]?.forEach { send(accountId, it, "balance-refresh") }
    }

    private fun send(accountId: Long, emitter: SseEmitter, name: String) {
        try {
            emitter.send(SseEmitter.event().name(name).data(mapOf("accountId" to accountId)))
        } catch (_: IOException) {
            remove(accountId, emitter)
        } catch (_: IllegalStateException) {
            remove(accountId, emitter)
        }
    }

    private fun remove(accountId: Long, emitter: SseEmitter) {
        connections.computeIfPresent(accountId) { _, emitters ->
            emitters.remove(emitter)
            emitters.takeIf { it.isNotEmpty() }
        }
    }
}
