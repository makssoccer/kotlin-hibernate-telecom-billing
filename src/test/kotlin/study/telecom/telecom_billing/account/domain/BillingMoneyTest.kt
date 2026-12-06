package study.telecom.telecom_billing.account.domain

import org.junit.jupiter.api.Test
import study.telecom.telecom_billing.packagecatalog.domain.TelecomPackage
import study.telecom.telecom_billing.subscriber.domain.Subscriber
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BillingMoneyTest {
    @Test
    fun `invalid top ups and credit limits leave amounts unchanged`() {
        val account = BillingAccount(Subscriber(phoneNumber = "balance", lastName = "Subscriber", firstName = "Alex"))
        account.topUp(BigDecimal("10.005"))
        account.changeCreditLimit(BigDecimal("2.005"))
        for (invalid in listOf("0", "-1")) {
            assertFailsWith<IllegalArgumentException> { account.topUp(BigDecimal(invalid)) }
        }
        assertFailsWith<IllegalArgumentException> { account.changeCreditLimit(BigDecimal("-1")) }
        assertEquals(BigDecimal("10.005"), account.balance)
        assertEquals(BigDecimal("2.005"), account.creditLimit)
    }

    @Test
    fun `package prices may be zero and reject negative amounts`() {
        val catalogPackage = TelecomPackage("Roaming", BigDecimal.ZERO)
        assertEquals(BigDecimal.ZERO, catalogPackage.monthlyFee)
        catalogPackage.updateDetails(catalogPackage.title, BigDecimal("1.005"))
        assertFailsWith<IllegalArgumentException> { TelecomPackage("Roaming", BigDecimal("-0.01")) }
        assertFailsWith<IllegalArgumentException> {
            catalogPackage.updateDetails(catalogPackage.title, BigDecimal("-0.01"))
        }
        assertEquals(BigDecimal("1.005"), catalogPackage.monthlyFee)
    }
}
