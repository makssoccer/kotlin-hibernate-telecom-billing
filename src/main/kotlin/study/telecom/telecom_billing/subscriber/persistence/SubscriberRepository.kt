package study.telecom.telecom_billing.subscriber.persistence

import org.hibernate.Session
import org.springframework.stereotype.Repository
import study.telecom.telecom_billing.subscriber.domain.Subscriber

@Repository
class SubscriberRepository {
    fun persist(session: Session, subscriber: Subscriber) {
        session.persist(subscriber)
    }

    fun findAll(session: Session): List<Subscriber> =
        session.createSelectionQuery("from Subscriber", Subscriber::class.java).resultList

    fun findById(session: Session, id: Long): Subscriber? =
        session.find(Subscriber::class.java, id)

    fun existsByPhoneNumber(session: Session, phoneNumber: String): Boolean =
        session.createSelectionQuery("select s.id from Subscriber s where s.phoneNumber = :phoneNumber", Long::class.javaObjectType)
            .setParameter("phoneNumber", phoneNumber)
            .setMaxResults(1)
            .resultList.isNotEmpty()

    // Один DELETE даёт число удалённых строк, а PostgreSQL проверяет FK даже при конкурентной вставке счёта.
    fun deleteById(session: Session, id: Long): Int =
        session.createMutationQuery("delete from Subscriber where id = :id")
            .setParameter("id", id)
            .executeUpdate()
}
