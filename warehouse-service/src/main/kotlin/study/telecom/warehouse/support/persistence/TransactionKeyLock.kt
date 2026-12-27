package study.telecom.warehouse.support.persistence

import org.hibernate.Session

internal fun Session.lockTransactionKey(key: String) {
    // Блокировка действует до конца транзакции, даже если записи с таким ключом ещё нет.
    createNativeQuery("select 1 from pg_advisory_xact_lock(hashtextextended(:key, 0))", Int::class.javaObjectType)
        .setParameter("key", key)
        .singleResult
}
