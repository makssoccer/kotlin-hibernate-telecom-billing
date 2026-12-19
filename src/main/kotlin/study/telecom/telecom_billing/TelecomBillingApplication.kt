package study.telecom.telecom_billing

import org.apache.kafka.clients.admin.NewTopic
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import org.springframework.kafka.config.TopicBuilder
import org.springframework.kafka.listener.DefaultErrorHandler
import org.springframework.util.backoff.FixedBackOff
import org.springframework.scheduling.annotation.EnableScheduling

@SpringBootApplication
@EnableScheduling
class TelecomBillingApplication {
    @Bean
    fun invoicePaidTopic(@Value("\${telecom.invoice-paid.topic}") name: String): NewTopic =
        TopicBuilder.name(name).partitions(1).replicas(1).build()

    @Bean
    fun invoicePaidResultTopic(@Value("\${telecom.invoice-paid.result-topic}") name: String): NewTopic =
        TopicBuilder.name(name).partitions(1).replicas(1).build()

    @Bean
    fun invoicePaidResultErrorHandler(): DefaultErrorHandler =
        DefaultErrorHandler(FixedBackOff(1000L, FixedBackOff.UNLIMITED_ATTEMPTS))

    @Bean
    fun balanceRefreshTopic(@Value("\${telecom.balance-refresh.topic}") name: String): NewTopic =
        TopicBuilder.name(name).partitions(1).replicas(1).build()
}

fun main(args: Array<String>) {
	runApplication<TelecomBillingApplication>(*args)
}
