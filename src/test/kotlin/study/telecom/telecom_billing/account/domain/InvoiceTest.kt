package study.telecom.telecom_billing.account.domain

import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import study.telecom.telecom_billing.subscriber.domain.Subscriber
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class InvoiceTest {
    @ParameterizedTest
    @ValueSource(strings = ["0", "-0.01"])
    fun `constructor rejects invalid amounts`(amount: String) {
        assertFailsWith<IllegalArgumentException> {
            val account = BillingAccount(Subscriber(phoneNumber = "invoice", lastName = "Subscriber", firstName = "Alex"))
            Invoice(account, BigDecimal(amount), YearMonth.of(2026, 12))
        }
    }

    @Test
    fun `issuing an invoice keeps its amount and uses the first day of the billing month`() {
        val account = BillingAccount(Subscriber(phoneNumber = "invoice", lastName = "Subscriber", firstName = "Alex"))
        val invoice = account.issueInvoice(BigDecimal("12.505"), YearMonth.of(2028, 2))

        assertEquals(BigDecimal("12.505"), invoice.amount)
        assertEquals(LocalDate.of(2028, 2, 1), invoice.billingMonth)
    }
}
