package study.telecom.telecom_billing.account.domain

class CreditLimitBelowDebtException : IllegalArgumentException("Balance is below the new credit limit")
