package study.telecom.telecom_billing.packagecatalog.application.exception

class TelecomPackageInUseException(cause: Throwable? = null) : RuntimeException("Telecom package is in use", cause)
