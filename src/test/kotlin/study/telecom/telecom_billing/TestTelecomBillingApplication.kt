package study.telecom.telecom_billing

import org.springframework.boot.fromApplication
import org.springframework.boot.with


fun main(args: Array<String>) {
	fromApplication<TelecomBillingApplication>().with(TestcontainersConfiguration::class).run(*args)
}
