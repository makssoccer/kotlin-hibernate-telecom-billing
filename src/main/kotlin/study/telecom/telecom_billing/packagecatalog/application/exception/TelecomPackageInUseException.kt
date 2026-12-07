package study.telecom.telecom_billing.packagecatalog.application.exception

class TelecomPackageInUseException(cause: Throwable) : RuntimeException("Telecom package is in use", cause)
