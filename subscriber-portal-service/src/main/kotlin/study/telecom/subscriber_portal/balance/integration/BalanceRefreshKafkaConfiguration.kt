package study.telecom.subscriber_portal.balance.integration

import org.apache.kafka.clients.consumer.ConsumerConfig
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory
import org.springframework.kafka.core.ConsumerFactory
import org.springframework.kafka.listener.CommonLoggingErrorHandler
import org.springframework.kafka.listener.ContainerProperties

@Configuration(proxyBeanMethods = false)
class BalanceRefreshKafkaConfiguration {
    @Bean
    fun balanceRefreshListenerFactory(consumerFactory: ConsumerFactory<String, String>):
        ConcurrentKafkaListenerContainerFactory<String, String> =
        ConcurrentKafkaListenerContainerFactory<String, String>().apply {
            setConsumerFactory(consumerFactory)
            containerProperties.ackMode = ContainerProperties.AckMode.MANUAL
            containerProperties.kafkaConsumerProperties.setProperty(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false")
            setCommonErrorHandler(CommonLoggingErrorHandler().apply { setAckAfterHandle(false) })
        }
}
