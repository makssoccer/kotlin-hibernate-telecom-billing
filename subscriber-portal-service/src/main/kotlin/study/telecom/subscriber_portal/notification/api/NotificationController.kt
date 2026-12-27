package study.telecom.subscriber_portal.notification.api

import java.time.Instant
import java.util.UUID
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import study.telecom.subscriber_portal.notification.application.NotificationService

@RestController
@RequestMapping("/api/portal/accounts/{accountId}/notifications")
class NotificationController(private val notifications: NotificationService) {
    data class NotificationResponse(val eventId: UUID, val invoiceId: Long, val paidAt: Instant, val message: String)

    @GetMapping
    fun findByAccount(@PathVariable("accountId") accountId: Long): List<NotificationResponse> =
        notifications.findByAccountId(accountId).map {
            NotificationResponse(it.eventId, it.invoiceId, it.paidAt, "Квитанция №${it.invoiceId} оплачена")
        }
}
