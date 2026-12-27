package study.telecom.subscriber_portal

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import org.springframework.kafka.listener.DefaultErrorHandler
import org.springframework.util.backoff.FixedBackOff

@SpringBootApplication
class SubscriberPortalApplication {
    @Bean
    fun kafkaErrorHandler(): DefaultErrorHandler =
        DefaultErrorHandler(FixedBackOff(0L, 0L))
}

fun main(args: Array<String>) {
    runApplication<SubscriberPortalApplication>(*args)
}
