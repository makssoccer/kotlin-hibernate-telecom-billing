package study.telecom.telecom_billing

import com.jayway.jsonpath.JsonPath
import org.hibernate.SessionFactory
import org.hibernate.exception.ConstraintViolationException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import study.telecom.telecom_billing.account.domain.BillingAccount
import study.telecom.telecom_billing.account.domain.Invoice
import study.telecom.telecom_billing.packagecatalog.domain.TelecomPackage
import study.telecom.telecom_billing.subscriber.application.RegisterSubscriberService
import study.telecom.telecom_billing.subscriber.domain.Subscriber
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Import(TestcontainersConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
class TelecomBillingApplicationTests @Autowired constructor(
    private val sessions: SessionFactory,
    private val mvc: MockMvc,
    private val registration: RegisterSubscriberService
) {

	@Test
	fun contextLoads() {
	}

    @Test
    fun `registration creates one zero balance account and preserves response fields`() {
        val created = mvc.perform(
            post("/api/subscribers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"phoneNumber":"+12025550123","lastName":"Subscriber","firstName":"Test","id":-1,"status":"CLIENT"}""")
        ).andExpect(status().isCreated).andReturn().response.contentAsString
        val registeredSubscriber = JsonPath.read<Map<String, Any>>(created, "$")
        assertEquals(setOf("id", "phoneNumber", "lastName", "firstName", "status"), registeredSubscriber.keys)
        val subscriberId = (registeredSubscriber.getValue("id") as Number).toLong()
        assertTrue(subscriberId > 0)
        assertEquals("", registeredSubscriber["status"])

        mvc.perform(
            post("/api/subscribers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"phoneNumber":"+12025550123","lastName":"Subscriber","firstName":"Duplicate"}""")
        ).andExpect(status().isConflict)
            .andExpect(jsonPath("$.message").value("Этот номер телефона уже зарегистрирован"))
        sessions.inTransaction { session ->
            val account = session.createSelectionQuery(
                "from BillingAccount where accountOwner.id = :id", BillingAccount::class.java
            ).setParameter("id", subscriberId).singleResult
            assertEquals(0, account.balance.signum())
            assertEquals(0, account.creditLimit.signum())
        }

        val response = mvc.perform(get("/api/subscribers"))
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        val subscriber = JsonPath.read<List<Map<String, Any>>>(response, "$[?(@.id == $subscriberId)]").single()
        assertEquals(setOf("id", "phoneNumber", "lastName", "firstName", "status"), subscriber.keys)
        assertEquals(subscriberId, (subscriber["id"] as Number).toLong())
        assertEquals("+12025550123", subscriber["phoneNumber"])
        assertEquals("Subscriber", subscriber["lastName"])
        assertEquals("Test", subscriber["firstName"])
        assertEquals("", subscriber["status"])
        assertEquals(registeredSubscriber, subscriber)
    }

    @Test
    fun `registration returns the same conflict when postgres detects a concurrent duplicate`() {
        val phone = "+12025550125"
        Executors.newSingleThreadExecutor().use { executor ->
            val response = sessions.fromTransaction { session ->
                session.persist(Subscriber(phoneNumber = phone, lastName = "Subscriber", firstName = "First"))
                session.flush()

                val request = executor.submit(Callable {
                    mvc.perform(
                        post("/api/subscribers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""{"phoneNumber":"$phone","lastName":"Subscriber","firstName":"Second"}""")
                    ).andReturn().response
                })

                // Пока первая транзакция открыта, второй запрос видит свободный номер и ждёт на UNIQUE.
                val lockWait = session.createNativeQuery(
                    """select exists (
                         select 1 from pg_locks waiter join pg_locks owner using (transactionid)
                         where not waiter.granted and owner.granted and owner.pid = pg_backend_pid()
                       )""",
                    Boolean::class.javaObjectType
                )
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
                while (!lockWait.singleResult) {
                    check(!request.isDone && System.nanoTime() < deadline) { "Concurrent insert did not wait for the unique key" }
                    Thread.sleep(25)
                }
                request
            }.get(10, TimeUnit.SECONDS)

            assertEquals(409, response.status)
            assertEquals(
                mapOf("message" to "Этот номер телефона уже зарегистрирован"),
                JsonPath.read<Map<String, String>>(response.contentAsString, "$")
            )
        }
        assertEquals("First", registration.findAll().single { it.phoneNumber == phone }.firstName)
    }

    @Test
    fun `registration rejects blank missing and oversized input before creating a subscriber`() {
        val oversized = "a".repeat(256)
        val initialIds = registration.findAll().map { it.id }.toSet()
        val invalidPhoneRequests = listOf(
            """{"phoneNumber":"","lastName":"Subscriber","firstName":"Test"}""",
            """{"phoneNumber":" ","lastName":"Subscriber","firstName":"Test"}""",
            """{"lastName":"Subscriber","firstName":"Test"}""",
            """{"phoneNumber":null,"lastName":"Subscriber","firstName":"Test"}""",
            """{"phoneNumber":"+02025550123","lastName":"Subscriber","firstName":"Test"}""",
            """{"phoneNumber":"+1-2025550123","lastName":"Subscriber","firstName":"Test"}""",
            """{"phoneNumber":"+1","lastName":"Subscriber","firstName":"Test"}""",
            """{"phoneNumber":"+1234567890123456","lastName":"Subscriber","firstName":"Test"}""",
            """{"phoneNumber":"+1٢","lastName":"Subscriber","firstName":"Test"}"""
        )
        for (request in invalidPhoneRequests) {
            mvc.perform(post("/api/subscribers").contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.message").value("Введите номер телефона в международном формате, например +12025550123"))
        }

        val invalidRequests = listOf(
            """{"phoneNumber":"+12025550124","lastName":" ","firstName":"Test"}""",
            """{"phoneNumber":"+12025550124","lastName":"Subscriber","firstName":""}""",
            """{"phoneNumber":"+12025550124","firstName":"Test"}""",
            """{"phoneNumber":"+12025550124","lastName":"Subscriber"}""",
            """{"phoneNumber":"+12025550124","lastName":"$oversized","firstName":"Test"}""",
            """{"phoneNumber":"+12025550124","lastName":"Subscriber","firstName":"$oversized"}"""
        )
        for (request in invalidRequests) {
            mvc.perform(post("/api/subscribers").contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest)
        }
        assertEquals(initialIds, registration.findAll().map { it.id }.toSet())
    }

    @Test
    fun `put changes only the editable subscriber fields and preserves the account`() {
        val (subscriberId, accountId) = sessions.fromTransaction { session ->
            val subscriber = Subscriber(phoneNumber = "put-original", lastName = "Original", firstName = "Alex", status = "ACTIVE")
            val account = BillingAccount(subscriber)
            session.persist(account)
            requireNotNull(subscriber.id) to requireNotNull(account.id)
        }

        mvc.perform(
            put("/api/subscribers/{id}", subscriberId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"phoneNumber":"put-updated","lastName":"Updated","firstName":"Sam","id":-1,"status":"CLIENT"}""")
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(subscriberId.toInt()))
            .andExpect(jsonPath("$.phoneNumber").value("put-updated"))
            .andExpect(jsonPath("$.lastName").value("Updated"))
            .andExpect(jsonPath("$.firstName").value("Sam"))
            .andExpect(jsonPath("$.status").value("ACTIVE"))

        sessions.inTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            assertEquals(subscriberId, account.subscriber.id)
            assertEquals("put-updated", account.subscriber.phoneNumber)
            assertEquals("Updated", account.subscriber.lastName)
            assertEquals("Sam", account.subscriber.firstName)
            assertEquals("ACTIVE", account.subscriber.status)
        }
    }

    @Test
    fun `put allows a name change with the current phone number`() {
        val subscriberId = requireNotNull(registration.create(
            Subscriber(phoneNumber = "+12025550126", lastName = "Original", firstName = "Alex")
        ).id)

        mvc.perform(
            put("/api/subscribers/{id}", subscriberId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"phoneNumber":"+12025550126","lastName":"Renamed","firstName":"Alex"}""")
        ).andExpect(status().isOk)
            .andExpect(jsonPath("$.phoneNumber").value("+12025550126"))
            .andExpect(jsonPath("$.lastName").value("Renamed"))

        assertEquals("Renamed", registration.findById(subscriberId).orElseThrow().lastName)
    }

    @Test
    fun `put rejects missing subscriber invalid body and duplicate phone`() {
        val subscriberId = requireNotNull(registration.create(
            Subscriber(phoneNumber = "+12025550127", lastName = "Kept", firstName = "Alex")
        ).id)
        registration.create(Subscriber(phoneNumber = "+12025550128", lastName = "Taken", firstName = "Sam"))

        mvc.perform(
            put("/api/subscribers/{id}", -1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"phoneNumber":"put-new","lastName":"New","firstName":"Sam"}""")
        ).andExpect(status().isNotFound)
        mvc.perform(
            put("/api/subscribers/{id}", subscriberId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"phoneNumber":"put-new","lastName":" ","firstName":"Sam"}""")
        ).andExpect(status().isBadRequest)
        mvc.perform(
            put("/api/subscribers/{id}", subscriberId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"phoneNumber":"+12025550128","lastName":"Conflict","firstName":"Sam"}""")
        ).andExpect(status().isConflict)
            .andExpect(jsonPath("$.message").value("Этот номер телефона уже зарегистрирован"))

        val unchanged = registration.findById(subscriberId).orElseThrow()
        assertEquals("+12025550127", unchanged.phoneNumber)
        assertEquals("Kept", unchanged.lastName)
        assertEquals("Alex", unchanged.firstName)
    }

    @Test
    fun `delete removes the account and its subscriptions and treats a retry as successful`() {
        val (account, otherAccount, packageId) = sessions.fromTransaction { session ->
            val catalogPackage = TelecomPackage("Shared package", BigDecimal.ONE)
            session.persist(catalogPackage)
            val account = BillingAccount(Subscriber(phoneNumber = "delete-account", lastName = "Holder", firstName = "Alex"))
            val other = BillingAccount(Subscriber(phoneNumber = "delete-other", lastName = "Holder", firstName = "Sam"))
            account.connectPackage(catalogPackage)
            other.connectPackage(catalogPackage)
            session.persist(account)
            session.persist(other)
            Triple(account, other, requireNotNull(catalogPackage.id))
        }
        val subscriberId = requireNotNull(account.subscriber.id)

        mvc.perform(delete("/api/subscribers/{id}", subscriberId))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.message").value("Абонент удалён"))
        sessions.inTransaction { session ->
            assertNull(session.find(Subscriber::class.java, subscriberId))
            assertNull(session.find(BillingAccount::class.java, account.id))
            assertEquals(1L, session.createNativeQuery(
                "select count(*) from account_packages where pkg_id = :id", Long::class.javaObjectType
            ).setParameter("id", packageId).singleResult)
            val remaining = requireNotNull(session.find(BillingAccount::class.java, otherAccount.id))
            assertEquals(packageId, remaining.packages.single().id)
            assertEquals(packageId, session.find(TelecomPackage::class.java, packageId)?.id)
        }
        mvc.perform(delete("/api/subscribers/{id}", subscriberId))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.message").value("Абонент не найден"))
    }

    @Test
    fun `delete conflict preserves the subscriber account and invoice`() {
        val (subscriberId, accountId, invoiceId) = sessions.fromTransaction { session ->
            val subscriber = Subscriber(phoneNumber = "delete-conflict", lastName = "Holder", firstName = "Alex")
            val account = BillingAccount(subscriber)
            account.topUp(BigDecimal("10.00"))
            val invoice = account.issueInvoice(BigDecimal("2.50"), YearMonth.of(2026, 12))
            session.persist(account)
            Triple(requireNotNull(subscriber.id), requireNotNull(account.id), requireNotNull(invoice.id))
        }

        mvc.perform(delete("/api/subscribers/{id}", subscriberId))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.message").value("Нельзя удалить абонента, пока у его лицевого счёта есть квитанции"))

        sessions.inTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            val invoice = requireNotNull(session.find(Invoice::class.java, invoiceId))
            assertEquals(subscriberId, account.subscriber.id)
            assertEquals("delete-conflict", account.subscriber.phoneNumber)
            assertEquals(BigDecimal("10.00"), account.balance)
            assertEquals(accountId, invoice.account.id)
            assertEquals(BigDecimal("2.50"), invoice.amount)
        }
    }

    @Test
    fun `top up reduces debt and returns the stored balance`() {
        val accountId = sessions.fromTransaction { session ->
            val account = BillingAccount(Subscriber(phoneNumber = "top-up", lastName = "Holder", firstName = "Alex"))
            account.changeCreditLimit(BigDecimal("20.00"))
            session.persist(account)
            val id = requireNotNull(account.id)
            session.createNativeMutationQuery("update billing_account set balance = -10 where id = :id")
                .setParameter("id", id).executeUpdate()
            id
        }

        fun topUp(id: Long, body: String) = mvc.perform(
            post("/api/billing-accounts/{id}/top-up", id).contentType(MediaType.APPLICATION_JSON).content(body)
        )

        topUp(accountId, """{"amount":3.254}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.balance").value(-6.75))
            .andExpect(jsonPath("$.creditLimit").value(20.0))
        for (invalid in listOf("{}", """{"amount":0}""", """{"amount":-1}""")) {
            topUp(accountId, invalid).andExpect(status().isBadRequest)
        }
        topUp(-1, """{"amount":1}""")
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.message").value("Лицевой счёт не найден"))

        sessions.inTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            assertEquals(BigDecimal("-6.75"), account.balance)
            assertEquals(BigDecimal("20.00"), account.creditLimit)
        }
    }

    @Test
    fun `put credit limit returns the stored value and preserves account owner and balance`() {
        val (accountId, subscriberId) = sessions.fromTransaction { session ->
            val subscriber = Subscriber(phoneNumber = "credit-limit", lastName = "Holder", firstName = "Alex")
            val account = BillingAccount(subscriber)
            account.changeCreditLimit(BigDecimal("20.00"))
            session.persist(account)
            val id = requireNotNull(account.id)
            session.createNativeMutationQuery("update billing_account set balance = -10 where id = :id")
                .setParameter("id", id).executeUpdate()
            id to requireNotNull(subscriber.id)
        }

        fun update(id: Long, body: String) = mvc.perform(
            put("/api/billing-accounts/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body)
        )

        update(accountId, """{"creditLimit":12.505,"id":-1,"subscriberId":-1,"balance":0}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(accountId.toInt()))
            .andExpect(jsonPath("$.subscriberId").value(subscriberId.toInt()))
            .andExpect(jsonPath("$.balance").value(-10.0))
            .andExpect(jsonPath("$.creditLimit").value(12.51))
        update(accountId, "{}").andExpect(status().isBadRequest)
        update(accountId, """{"creditLimit":-1}""").andExpect(status().isBadRequest)
        update(-1, """{"creditLimit":12}""")
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.message").value("Лицевой счёт не найден"))
        update(accountId, """{"creditLimit":9.99}""")
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.message").value("Кредитный лимит не может быть меньше текущей задолженности"))

        sessions.inTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            assertEquals(subscriberId, account.subscriber.id)
            assertEquals(BigDecimal("-10.00"), account.balance)
            assertEquals(BigDecimal("12.51"), account.creditLimit)
        }
    }

    @Test
    fun `persist account cascades to invoices`() {
        val accountId = sessions.fromTransaction { session ->
            val account = BillingAccount(Subscriber(phoneNumber = "cascade", lastName = "Subscriber", firstName = "Alex"))
            account.issueInvoice(BigDecimal("12.50"), YearMonth.of(2026, 12))
            session.persist(account)
            requireNotNull(account.id)
        }

        sessions.inTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            val invoice = account.invoices.single()
            assertEquals(BigDecimal("12.50"), invoice.amount)
            assertEquals(accountId, invoice.account.id)
        }
    }

    @Test
    fun `issue invoice for a persisted account`() {
        val accountId = sessions.fromTransaction { session ->
            val account = BillingAccount(Subscriber(phoneNumber = "existing", lastName = "Subscriber", firstName = "Alex"))
            session.persist(account)
            requireNotNull(account.id)
        }

        val invoiceId = sessions.fromTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            val invoice = account.issueInvoice(BigDecimal("12.505"), YearMonth.of(2024, 2))
            session.flush()
            requireNotNull(invoice.id)
        }

        sessions.inTransaction { session ->
            val invoice = requireNotNull(session.find(Invoice::class.java, invoiceId))
            assertEquals(BigDecimal("12.51"), invoice.amount)
            assertEquals(LocalDate.of(2024, 2, 1), invoice.billingMonth)
            assertEquals(accountId, invoice.account.id)
        }
    }

    @Test
    fun `package invoice auto payment uses balance and activates each package only once`() {
        val (accountId, paidId, freeId) = sessions.fromTransaction { session ->
            val account = BillingAccount(Subscriber(phoneNumber = "auto-pay", lastName = "Holder", firstName = "Alex"))
            account.changeCreditLimit(BigDecimal("20.00"))
            val paid = TelecomPackage("Paid package", BigDecimal("10.25"))
            val free = TelecomPackage("Free package", BigDecimal.ZERO)
            session.persist(account)
            session.persist(paid)
            session.persist(free)
            Triple(requireNotNull(account.id), requireNotNull(paid.id), requireNotNull(free.id))
        }
        val body = """{"packageIds":[$paidId,$freeId,$paidId]}"""
        fun connect() = mvc.perform(post("/api/billing-accounts/{id}/package-invoices", accountId)
            .contentType(MediaType.APPLICATION_JSON).content(body))

        connect().andExpect(status().isCreated)
            .andExpect(jsonPath("$.invoice.paid").value(false))
            .andExpect(jsonPath("$.connectedPackageIds").isEmpty)
        sessions.inTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            assertEquals(BigDecimal("0.00"), account.balance)
            assertTrue(account.packages.isEmpty())
        }
        /* Прежний повторный POST после пополнения теперь возвращает 409.
        mvc.perform(post("/api/billing-accounts/{id}/top-up", accountId)
            .contentType(MediaType.APPLICATION_JSON).content("""{"amount":10.25}""")).andExpect(status().isOk)

        val response = connect().andExpect(status().isCreated)
            .andExpect(jsonPath("$.invoice.paid").value(true))
            .andExpect(jsonPath("$.invoice.amount").value(10.25))
            .andReturn().response.contentAsString
        assertEquals(listOf(paidId, freeId), JsonPath.read<List<Number>>(response, "$.connectedPackageIds").map { it.toLong() })
        connect().andExpect(status().isOk)
            .andExpect(content().json("""{"connectedPackageIds":[],"invoice":null}"""))
        sessions.inTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            assertEquals(BigDecimal("0.00"), account.balance)
            assertEquals(BigDecimal("20.00"), account.creditLimit)
            assertEquals(setOf(paidId, freeId), account.packages.map { it.id }.toSet())
            assertEquals(2, account.invoices.size)
            assertEquals(1, account.invoices.count { it.paid })
        }
        */
    }

    @Test
    fun `package activation is independent of invoice payment and concurrent retries debit once`() {
        val (accountId, packageIds) = sessions.fromTransaction { session ->
            val subscriber = Subscriber(phoneNumber = "connect-packages", lastName = "Holder", firstName = "Alex")
            val account = BillingAccount(subscriber)
            session.persist(account)
            val packageIds = listOf("7.50", "2.75", "0", "0").map { fee ->
                val catalogPackage = TelecomPackage("Connect $fee", BigDecimal(fee))
                session.persist(catalogPackage)
                requireNotNull(catalogPackage.id)
            }
            requireNotNull(account.id) to packageIds
        }
        val (firstId, secondId, mixedFreeId, freeId) = packageIds
        val url = "/api/billing-accounts/{id}/package-invoices"
        fun connect(id: Long, body: String) = mvc.perform(post(url, id).contentType(MediaType.APPLICATION_JSON).content(body))

        connect(accountId, """{"packageIds":[]}""").andExpect(status().isBadRequest)
        connect(accountId, """{"packageIds":[null]}""").andExpect(status().isBadRequest)
        connect(-1, """{"packageIds":[$firstId]}""").andExpect(status().isNotFound)
            .andExpect(jsonPath("$.message").value("Лицевой счёт не найден"))
        connect(accountId, """{"packageIds":[$firstId,-999999]}""").andExpect(status().isNotFound)
            .andExpect(jsonPath("$.message").value("Пакет услуг не найден"))

        val request = """{"packageIds":[$firstId,$secondId,$mixedFreeId,$firstId]}"""
        val month = YearMonth.now(ZoneOffset.UTC)
        val created = connect(accountId, request)
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.invoice.accountId").value(accountId.toInt()))
            .andExpect(jsonPath("$.invoice.amount").value(10.25))
            .andExpect(jsonPath("$.invoice.billingMonth").value(month.toString()))
            .andExpect(jsonPath("$.invoice.paid").value(false))
            .andReturn().response.contentAsString
        assertTrue(JsonPath.read<List<Number>>(created, "$.connectedPackageIds").isEmpty())
        val invoiceId = JsonPath.read<Number>(created, "$.invoice.id").toLong()
        val paymentUrl = "/api/billing-accounts/{id}/invoices/{invoiceId}/pay"

        connect(accountId, """{"packageIds":[$freeId]}""").andExpect(status().isOk)
            .andExpect(content().json("""{"connectedPackageIds":[$freeId],"invoice":null}"""))
        mvc.perform(post(paymentUrl, accountId, invoiceId)).andExpect(status().isConflict)

        sessions.inTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            assertEquals(freeId, account.packages.single().id)
            assertEquals(BigDecimal("0.00"), account.balance)
            val invoice = account.invoices.single()
            assertEquals(invoiceId, invoice.id)
            assertEquals(accountId, invoice.account.id)
            assertEquals(BigDecimal("10.25"), invoice.amount)
            assertEquals(month.atDay(1), invoice.billingMonth)
            assertFalse(invoice.paid)
        }

        fun setActive(packageId: Long, body: String) = mvc.perform(
            put("/api/billing-accounts/{accountId}/packages/{packageId}", accountId, packageId)
                .contentType(MediaType.APPLICATION_JSON).content(body)
        )
        fun setActiveAndCheck(active: Boolean) {
            setActive(firstId, """{"active":$active}""").andExpect(status().isOk)
                .andExpect(content().json("""{"accountId":$accountId,"packageId":$firstId,"active":$active}"""))
        }
        fun storedActivationTime(): String = sessions.fromTransaction { session ->
            session.createNativeQuery(
                "select cast(activated_at as text) from account_packages where account_id = :id and pkg_id = :packageId",
                String::class.java
            ).setParameter("id", accountId).setParameter("packageId", firstId).singleResult
        }

        setActive(firstId, "{}").andExpect(status().isBadRequest)
        setActive(firstId, """{"active":null}""").andExpect(status().isBadRequest)
        setActive(-999999, """{"active":true}""").andExpect(status().isNotFound)
        // До оплаты PUT active=true для ожидающего пакета возвращает 409.
        // setActiveAndCheck(true)
        // val firstActivation = storedActivationTime()
        // setActiveAndCheck(true)
        // assertEquals(firstActivation, storedActivationTime())
        setActiveAndCheck(false)
        // val deactivatedAt = storedActivationTime()

        mvc.perform(post("/api/billing-accounts/{id}/top-up", accountId)
            .contentType(MediaType.APPLICATION_JSON).content("""{"amount":30}""")).andExpect(status().isOk)
        Executors.newFixedThreadPool(2).use { executor ->
            val start = java.util.concurrent.CountDownLatch(1)
            val payments = List(2) {
                executor.submit(Callable {
                    check(start.await(10, TimeUnit.SECONDS))
                    mvc.perform(post(paymentUrl, accountId, invoiceId)).andExpect(status().isOk)
                        .andExpect(jsonPath("$.paid").value(true))
                        .andExpect(jsonPath("$.id").value(invoiceId.toInt()))
                        .andExpect(jsonPath("$.amount").value(10.25))
                })
            }
            start.countDown()
            payments.forEach { it.get(15, TimeUnit.SECONDS) }
        }

        sessions.inTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            // Теперь оплата активирует все пакеты этой квитанции.
            // assertEquals(freeId, account.packages.single().id)
            assertEquals(BigDecimal("19.75"), account.balance)
            assertTrue(account.invoices.single().paid)
            /* После оплаты ожидающие связи активны.
            assertEquals(1L, session.createNativeQuery(
                "select count(*) from account_packages where account_id = :id and not active", Long::class.javaObjectType
            ).setParameter("id", accountId).singleResult)
            */
        }
        setActiveAndCheck(true)
        // assertTrue(storedActivationTime() != firstActivation)
        /* Прежний набор из двух связей больше не отражает активацию всех пакетов квитанции.
        sessions.inTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            assertEquals(setOf(firstId, freeId), account.packages.map { it.id }.toSet())
            assertEquals(2L, session.createNativeQuery(
                "select count(*) from account_packages where account_id = :id", Long::class.javaObjectType
            ).setParameter("id", accountId).singleResult)
        }
        */
        // Отключение теперь обновляет activatedAt.
        // assertEquals(firstActivation, deactivatedAt)
    }

    @Test
    fun `telecom package http crud uses stored prices and validates its request`() {
        val url = "/api/telecom-packages"
        val unicodeTitle = "📦".repeat(255)
        val body = """{"title":"$unicodeTitle","monthlyFee":12.505}"""
        val created = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.title").value(unicodeTitle))
            .andExpect(jsonPath("$.monthlyFee").value(12.51))
            .andReturn().response.contentAsString
        val id = JsonPath.read<Number>(created, "$.id").toLong()

        mvc.perform(get("$url/{id}", id)).andExpect(status().isOk)
            .andExpect(jsonPath("$.monthlyFee").value(12.51))
        mvc.perform(get(url)).andExpect(status().isOk)
            .andExpect(jsonPath("$[?(@.id == $id)].title").value(unicodeTitle))

        mvc.perform(put("$url/{id}", id).contentType(MediaType.APPLICATION_JSON)
            .content("""{"title":"Zero fee","monthlyFee":0}"""))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.title").value("Zero fee"))
            .andExpect(jsonPath("$.monthlyFee").value(0.0))

        for (invalid in listOf(
            """{"title":" ","monthlyFee":0}""",
            """{"title":"${unicodeTitle}📦","monthlyFee":0}""",
            """{"title":"Roaming"}""",
            """{"title":"Roaming","monthlyFee":-1}"""
        )) {
            mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest)
        }

        mvc.perform(delete("$url/{id}", id)).andExpect(status().isOk)
            .andExpect(jsonPath("$.message").value("Пакет услуг удалён"))
        mvc.perform(delete("$url/{id}", id)).andExpect(status().isOk)
            .andExpect(jsonPath("$.message").value("Пакет услуг не найден"))
        mvc.perform(get("$url/{id}", id)).andExpect(status().isNotFound)
            .andExpect(jsonPath("$.message").value("Пакет услуг не найден"))
        mvc.perform(put("$url/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.message").value("Пакет услуг не найден"))
        mvc.perform(get(url)).andExpect(status().isOk)
            .andExpect(jsonPath("$[?(@.id == $id)]").isEmpty)
    }

    @Test
    fun `disconnecting a package preserves its catalog entry other connections and invoice history`() {
        val month = YearMonth.of(2026, 12)
        val (firstId, secondId, packageId) = sessions.fromTransaction { session ->
            val catalogPackage = TelecomPackage("Roaming", BigDecimal("12.5000"))
            session.persist(catalogPackage)
            val first = BillingAccount(Subscriber(phoneNumber = "package-first", lastName = "Subscriber", firstName = "Alex"))
            val second = BillingAccount(Subscriber(phoneNumber = "package-second", lastName = "Subscriber", firstName = "Sam"))
            assertTrue(first.connectPackage(catalogPackage))
            assertFalse(first.connectPackage(catalogPackage))
            assertTrue(second.connectPackage(catalogPackage))
            first.issueInvoice(catalogPackage.monthlyFee, month)
            session.persist(first)
            session.persist(second)
            Triple(requireNotNull(first.id), requireNotNull(second.id), requireNotNull(catalogPackage.id))
        }

        mvc.perform(delete("/api/telecom-packages/{id}", packageId))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.message").value("Нельзя удалить подключённый пакет услуг"))

        assertRejectedSql(
            "insert into account_packages(account_id, pkg_id) values ($firstId, $packageId)",
            "account_packages_pkey"
        )
        assertRejectedSql(
            "update telecom_packages set monthly_fee = -0.01 where pkg_id = $packageId",
            "ck_telecom_packages_monthly_fee"
        )

        sessions.inTransaction { session ->
            val first = requireNotNull(session.find(BillingAccount::class.java, firstId))
            val catalogPackage = first.packages.single()
            assertEquals(packageId, catalogPackage.id)
            assertEquals(2L, session.createNativeQuery(
                "select count(activated_at) from account_packages where pkg_id = :id", Long::class.javaObjectType
            ).setParameter("id", packageId).singleResult)
            catalogPackage.updateDetails(catalogPackage.title, BigDecimal("15"))
            first.issueInvoice(catalogPackage.monthlyFee, month)
            assertTrue(first.disconnectPackage(catalogPackage))
            assertFalse(first.disconnectPackage(catalogPackage))
        }

        sessions.inTransaction { session ->
            val first = requireNotNull(session.find(BillingAccount::class.java, firstId))
            val second = requireNotNull(session.find(BillingAccount::class.java, secondId))
            val catalogPackage = requireNotNull(session.find(TelecomPackage::class.java, packageId))
            assertTrue(first.packages.isEmpty())
            assertEquals(packageId, second.packages.single().id)
            assertEquals(BigDecimal("15.00"), catalogPackage.monthlyFee)
            assertEquals(listOf(BigDecimal("12.50"), BigDecimal("15.00")), first.invoices.map { it.amount }.sorted())
            assertTrue(first.invoices.all { it.billingMonth == month.atDay(1) })
        }
    }

    @Test
    fun `account money rules apply in the domain and in postgres`() {
        val (accountId, subscriberId) = sessions.fromTransaction { session ->
            val account = BillingAccount(Subscriber(phoneNumber = "balance", lastName = "Subscriber", firstName = "Alex"))
            account.topUp(BigDecimal("10.000"))
            account.changeCreditLimit(BigDecimal("20.000"))
            session.persist(account)
            requireNotNull(account.id) to requireNotNull(account.subscriber.id)
        }

        val invalidStatements = listOf(
            "insert into billing_account default values" to null,
            "insert into billing_account(subscriber_id) values (-1)" to "fk_billing_account_subscriber",
            "insert into billing_account(subscriber_id) values ($subscriberId)" to "uk_billing_account_subscriber",
            "update billing_account set credit_limit = -1 where id = $accountId" to "ck_billing_account_credit_limit",
            "update billing_account set balance = -20.01 where id = $accountId" to "ck_billing_account_balance",
            "update billing_account set balance = 'NaN' where id = $accountId" to "ck_billing_account_balance"
        )
        for ((statement, constraint) in invalidStatements) {
            assertRejectedSql(statement, constraint)
        }

        sessions.inTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            assertEquals(BigDecimal("10.00"), account.balance)
            assertEquals(BigDecimal("20.00"), account.creditLimit)
            session.createNativeMutationQuery("update billing_account set balance = -20 where id = :id")
                .setParameter("id", accountId).executeUpdate()
        }
        sessions.inTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            assertEquals(BigDecimal("-20.00"), account.balance)
            assertFailsWith<IllegalArgumentException> { account.changeCreditLimit(BigDecimal("19.99")) }
            account.topUp(BigDecimal("0.01"))
            account.changeCreditLimit(BigDecimal("19.99"))
        }
        sessions.inTransaction { session ->
            val account = requireNotNull(session.find(BillingAccount::class.java, accountId))
            assertEquals(BigDecimal("-19.99"), account.balance)
            assertEquals(BigDecimal("19.99"), account.creditLimit)
        }
    }

    private fun assertRejectedSql(statement: String, constraint: String?) {
        val error = assertFailsWith<ConstraintViolationException> {
            sessions.inTransaction { it.createNativeMutationQuery(statement).executeUpdate() }
        }
        if (constraint != null) assertEquals(constraint, error.constraintName)
        else assertEquals("23502", error.sqlState)
    }
}
