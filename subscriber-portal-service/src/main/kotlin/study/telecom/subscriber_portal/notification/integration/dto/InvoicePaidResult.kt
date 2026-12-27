package study.telecom.subscriber_portal.notification.integration.dto

enum class ProcessingStatus { SUCCESS, FAILED }

data class InvoicePaidResult(
    val status: ProcessingStatus,
    val errorCode: String? = null,
    val errorMessage: String? = null
) {
    companion object {
        fun invalid(message: String) =
            InvoicePaidResult(ProcessingStatus.FAILED, "VALIDATION_ERROR", message)

        fun unreadable(message: String) =
            InvoicePaidResult(ProcessingStatus.FAILED, "DESERIALIZATION_ERROR", message)
    }
}
