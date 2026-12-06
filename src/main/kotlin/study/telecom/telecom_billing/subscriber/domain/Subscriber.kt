package study.telecom.telecom_billing.subscriber.domain

import jakarta.persistence.Access
import jakarta.persistence.AccessType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Access(AccessType.FIELD)
@Table(name = "subscribers")
// Конструктор без аргументов нужен Hibernate при загрузке из БД.
class Subscriber protected constructor() {
    // @field: размещает аннотации на JVM-поле. Hibernate записывает id напрямую при FIELD access.
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        private set

    //todo алидация на колличество символоов
    @field:Column(name = "phone_number", nullable = false, unique = true)
    var phoneNumber: String = ""

    @field:Column(name = "last_name", nullable = false)
    var lastName: String = ""

    @field:Column(name = "first_name", nullable = false)
    var firstName: String = ""

    @field:Column(name = "status", nullable = false)
    var status: String = ""

    constructor(phoneNumber: String, lastName: String, firstName: String, status: String = "") : this() {
        this.phoneNumber = phoneNumber
        this.lastName = lastName
        this.firstName = firstName
        this.status = status
    }
}
