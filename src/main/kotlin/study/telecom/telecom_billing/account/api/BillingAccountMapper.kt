package study.telecom.telecom_billing.account.api

import study.telecom.telecom_billing.account.api.dto.BillingAccountResponse
import study.telecom.telecom_billing.account.domain.BillingAccount

object BillingAccountMapper {
    fun toDto(account: BillingAccount): BillingAccountResponse =
        BillingAccountResponse(
            id = requireNotNull(account.id),
            subscriberId = requireNotNull(account.subscriber.id),
            balance = account.balance,
            creditLimit = account.creditLimit
        )
}
