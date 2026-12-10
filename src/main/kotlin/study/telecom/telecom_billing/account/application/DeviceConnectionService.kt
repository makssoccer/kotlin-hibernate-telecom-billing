package study.telecom.telecom_billing.account.application

import org.hibernate.SessionFactory
import org.springframework.stereotype.Service
import study.telecom.telecom_billing.account.application.exception.BillingAccountNotFoundException
import study.telecom.telecom_billing.account.application.exception.DeviceOrderConflictException
import study.telecom.telecom_billing.account.domain.DeviceConnection
import study.telecom.telecom_billing.account.integration.WarehouseClient
import study.telecom.telecom_billing.account.persistence.BillingAccountRepository
import study.telecom.telecom_billing.account.persistence.DeviceConnectionRepository
import study.telecom.telecom_billing.packagecatalog.application.exception.TelecomPackageNotFoundException
import study.telecom.telecom_billing.packagecatalog.persistence.TelecomPackageRepository

@Service
class DeviceConnectionService(
    private val sessions: SessionFactory,
    private val accounts: BillingAccountRepository,
    private val packages: TelecomPackageRepository,
    private val connections: DeviceConnectionRepository,
    private val warehouse: WarehouseClient
) {
    fun order(accountId: Long, packageId: Long): DeviceConnectionResult {
        // Сохраняем UUID до обращения на склад, чтобы он пережил сбой HTTP.
        val order = sessions.fromTransaction { session ->
            val account = accounts.findByIdForUpdate(session, accountId) ?: throw BillingAccountNotFoundException()
            val telecomPackage = packages.findByIdForShare(session, packageId) ?: throw TelecomPackageNotFoundException()
            val deviceType = telecomPackage.requiredDeviceType
                ?: throw DeviceOrderConflictException("Для этого пакета приставка не требуется")
            if (account.packages.none { it.id == packageId }) {
                throw DeviceOrderConflictException("Сначала подключите пакет услуг")
            }
            connections.find(session, accountId, packageId)
                ?: DeviceConnection(accountId, packageId, deviceType).also { connections.persist(session, it) }
        }
        if (order.warehouseReservationId != null) return toResult(order)

        // HTTP идёт вне транзакции. Если ответ потеряется, тот же UUID вернёт уже созданный резерв.
        val reservation = warehouse.reserve(order.warehouseRequestId, order.deviceType)
            ?: throw DeviceOrderConflictException("Нет свободных приставок типа ${order.deviceType.name}")

        // Фиксируем ответ склада в отдельной короткой транзакции под блокировкой счёта.
        return sessions.fromTransaction { session ->
            accounts.findByIdForUpdate(session, accountId) ?: throw BillingAccountNotFoundException()
            val current = checkNotNull(connections.find(session, accountId, packageId))
            if (current.warehouseReservationId == null) {
                current.recordReservation(reservation.id, reservation.serialNumber)
            }
            toResult(current)
        }
    }

    private fun toResult(order: DeviceConnection) = DeviceConnectionResult(
        order.warehouseRequestId, checkNotNull(order.warehouseReservationId),
        checkNotNull(order.serialNumber), order.deviceType
    )
}
