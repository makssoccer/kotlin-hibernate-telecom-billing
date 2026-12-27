package study.telecom.telecom_billing.account.domain.exception

class CreditLimitBelowDebtException : IllegalArgumentException("Balance is below the new credit limit")
