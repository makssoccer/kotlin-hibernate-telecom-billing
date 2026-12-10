package study.telecom.telecom_billing.packagecatalog.application

import java.math.BigDecimal
import org.hibernate.SessionFactory
import org.springframework.stereotype.Service
import study.telecom.telecom_billing.packagecatalog.application.exception.PackageHasDeviceConnectionException
import study.telecom.telecom_billing.packagecatalog.application.exception.TelecomPackageInUseException
import study.telecom.telecom_billing.packagecatalog.application.exception.TelecomPackageNotFoundException
import study.telecom.telecom_billing.packagecatalog.domain.DeviceType
import study.telecom.telecom_billing.packagecatalog.domain.TelecomPackage
import study.telecom.telecom_billing.packagecatalog.domain.exception.InvalidDeviceTypeException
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

    fun update(
        id: Long,
        title: String,
        monthlyFee: BigDecimal,
        requiredDeviceType: DeviceType? = null
    ): TelecomPackage =
        sessionFactory.fromTransaction { session ->
            val telecomPackage = packages.findById(session, id) ?: throw TelecomPackageNotFoundException()
            if (requiredDeviceType != null && requiredDeviceType != telecomPackage.requiredDeviceType) {
                throw InvalidDeviceTypeException("Тип приставки для созданного пакета нельзя изменить")
            }
            telecomPackage.updateDetails(title, monthlyFee)
            session.flush()
            session.refresh(telecomPackage)
            telecomPackage
        }

    fun delete(id: Long): Boolean =
        sessionFactory.fromTransaction { session ->
            // Запись связи сначала блокирует счёт, затем пакет. Удаление блокирует только пакет.
            packages.findByIdForUpdate(session, id) ?: return@fromTransaction false
            if (packages.hasAccountLinks(session, id)) throw TelecomPackageInUseException()
            if (packages.hasDeviceOrders(session, id)) throw PackageHasDeviceConnectionException()
            packages.deleteById(session, id) == 1
        }
}
