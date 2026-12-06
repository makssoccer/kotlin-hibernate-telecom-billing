package study.telecom.telecom_billing.packagecatalog.application

class TelecomPackageNotFoundException : RuntimeException("Telecom package does not exist")

class TelecomPackageInUseException(cause: Throwable) : RuntimeException("Telecom package is in use", cause)

