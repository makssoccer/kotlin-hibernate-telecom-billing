package study.telecom.telecom_billing.packagecatalog.application

import java.math.BigDecimal
import org.hibernate.SessionFactory
import org.hibernate.exception.ConstraintViolationException
import org.springframework.stereotype.Service
import study.telecom.telecom_billing.packagecatalog.application.exception.TelecomPackageInUseException
import study.telecom.telecom_billing.packagecatalog.application.exception.TelecomPackageNotFoundException
import study.telecom.telecom_billing.packagecatalog.domain.TelecomPackage
import study.telecom.telecom_billing.packagecatalog.persistence.TelecomPackageRepository

@Service
class TelecomPackageService(
    private val packages: TelecomPackageRepository,
    private val sessionFactory: SessionFactory
) {
    fun findAll(): List<TelecomPackage> = sessionFactory.fromTransaction { packages.findAll(it) }

    fun findById(id: Long): TelecomPackage =
        sessionFactory.fromTransaction { packages.findById(it, id) ?: throw TelecomPackageNotFoundException() }

    fun create(telecomPackage: TelecomPackage): TelecomPackage =
        sessionFactory.fromTransaction { session ->
            packages.persist(session, telecomPackage)
            session.refresh(telecomPackage)
            telecomPackage
        }

    fun update(id: Long, title: String, monthlyFee: BigDecimal): TelecomPackage =
        sessionFactory.fromTransaction { session ->
            val telecomPackage = packages.findById(session, id) ?: throw TelecomPackageNotFoundException()
            telecomPackage.updateDetails(title, monthlyFee)
            session.flush()
            session.refresh(telecomPackage)
            telecomPackage
        }

    fun delete(id: Long): Boolean =
        try {
            sessionFactory.fromTransaction { packages.deleteById(it, id) == 1 }
        } catch (e: ConstraintViolationException) {
            if (e.constraintName == "account_packages_pkg_id_fkey") throw TelecomPackageInUseException(e)
            throw e
        }
}
