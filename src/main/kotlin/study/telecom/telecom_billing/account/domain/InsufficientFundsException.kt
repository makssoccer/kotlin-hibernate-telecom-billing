package study.telecom.telecom_billing.account.domain

class InsufficientFundsException : IllegalStateException("Insufficient funds to pay the invoice")
