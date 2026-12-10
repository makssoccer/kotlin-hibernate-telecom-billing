package study.telecom.telecom_billing.subscriber.application

import java.util.Optional
import org.hibernate.Session
import org.hibernate.SessionFactory
import org.springframework.stereotype.Service
import study.telecom.telecom_billing.account.application.exception.AccountHasDeviceConnectionException
import study.telecom.telecom_billing.account.domain.BillingAccount
import study.telecom.telecom_billing.account.persistence.BillingAccountRepository
import study.telecom.telecom_billing.account.persistence.DeviceConnectionRepository
import study.telecom.telecom_billing.account.persistence.InvoiceRepository
import study.telecom.telecom_billing.subscriber.application.exception.InvalidSubscriberPhoneException
import study.telecom.telecom_billing.subscriber.application.exception.SubscriberHasInvoicesException
import study.telecom.telecom_billing.subscriber.application.exception.SubscriberNotFoundException
import study.telecom.telecom_billing.subscriber.application.exception.SubscriberPhoneConflictException
import study.telecom.telecom_billing.subscriber.domain.Subscriber
import study.telecom.telecom_billing.subscriber.persistence.SubscriberRepository

private val internationalPhoneFormat = Regex("""\+[1-9][0-9]{1,14}""")

@Service
class RegisterSubscriberService(
    private val subscriberRepository: SubscriberRepository,
    private val billingAccountRepository: BillingAccountRepository,
    private val invoices: InvoiceRepository,
    private val deviceConnections: DeviceConnectionRepository,
    private val sessionFactory: SessionFactory
) {
    // Hibernate открывает Session, фиксирует транзакцию и выполняет откат при исключении.
    fun findAll(): List<Subscriber> =
        sessionFactory.fromTransaction { subscriberRepository.findAll(it) }

    fun findById(id: Long): Optional<Subscriber> =
        sessionFactory.fromTransaction { Optional.ofNullable(subscriberRepository.findById(it, id)) }

    // TODO: Добавить проверку непустого ФИО при создании Subscriber
    fun create(subscriber: Subscriber): Subscriber {
        if (!internationalPhoneFormat.matches(subscriber.phoneNumber)) throw InvalidSubscriberPhoneException()
        return sessionFactory.fromTransaction { session ->
            requireAvailablePhone(session, subscriber.phoneNumber)
            subscriberRepository.persist(session, subscriber)
            billingAccountRepository.persist(session, BillingAccount(subscriber))
            subscriber
        }
    }

    fun update(id: Long, phoneNumber: String, lastName: String, firstName: String): Subscriber =
        sessionFactory.fromTransaction { session ->
            val subscriber = subscriberRepository.findByIdForUpdate(session, id) ?: throw SubscriberNotFoundException()
            if (subscriber.phoneNumber != phoneNumber) {
                requireAvailablePhone(session, phoneNumber)
                subscriber.phoneNumber = phoneNumber
            }
            subscriber.lastName = lastName
            subscriber.firstName = firstName
            subscriber
        }

    fun delete(id: Long): Boolean =
        sessionFactory.fromTransaction { session ->
            val account = billingAccountRepository.findBySubscriberIdForUpdate(session, id)
            if (account != null) {
                val accountId = requireNotNull(account.id)
                if (invoices.existsByAccountId(session, accountId)) throw SubscriberHasInvoicesException()
                if (deviceConnections.existsByAccountId(session, accountId)) throw AccountHasDeviceConnectionException()
                billingAccountRepository.remove(session, account)
                // remove ставит DELETE в очередь. flush выполняет его до запроса удаления абонента.
                session.flush()
            }
            subscriberRepository.deleteById(session, id) == 1
        }


    private fun requireAvailablePhone(session: Session, phoneNumber: String) {
        subscriberRepository.lockPhoneNumber(session, phoneNumber)
        if (subscriberRepository.existsByPhoneNumber(session, phoneNumber)) throw SubscriberPhoneConflictException()
    }

}
