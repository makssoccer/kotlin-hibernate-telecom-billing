package study.telecom.telecom_billing.account.api.dto

import java.math.BigDecimal

data class BalanceResponse(val accountId: Long, val balance: BigDecimal)
