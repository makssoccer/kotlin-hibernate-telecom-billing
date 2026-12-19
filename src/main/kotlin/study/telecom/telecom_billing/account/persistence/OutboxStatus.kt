package study.telecom.telecom_billing.account.persistence

enum class OutboxStatus { NEW, PROCESSING, AWAITING_RESULT, SUCCESS, FAILED, DEAD }
