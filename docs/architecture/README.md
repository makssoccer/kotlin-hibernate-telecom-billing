# Как взаимодействуют сервисы

[К запуску и портам](../../README.md) · [Billing](../../telecom-billing/README.md) · [Warehouse](../../warehouse-service/README.md) · [Portal](../../subscriber-portal-service/README.md) · [Gateway](../../api-gateway/README.md)

У каждого сервиса с данными своя PostgreSQL. Billing хранит деньги и квитанции, Warehouse отвечает за конкретные устройства, Portal хранит уведомления и аудит доставки. Gateway проксирует чтение каталога и не открывает транзакций в базах сервисов.

## Оплата квитанции

```mermaid
sequenceDiagram
    participant C as Клиент
    participant B as Billing
    participant DB as PostgreSQL Billing
    participant K as Kafka
    participant P as Portal
    C->>B: POST /api/billing-accounts/{accountId}/invoices/{invoiceId}/pay
    B->>DB: Заблокировать счёт и проверить квитанцию
    opt Первая успешная оплата
        B->>DB: Списать сумму, отметить оплату и записать outbox
    end
    B->>DB: COMMIT
    B-->>C: Результат оплаты
    B->>K: billing.invoice-paid.v1
    K->>P: InvoicePaid
    P->>P: Проверить eventId и сохранить уведомление
    P->>K: billing.invoice-paid-result.v1
    K->>B: Результат обработки
```

Счёт блокируется до проверки квитанции. Две параллельные оплаты одного счёта проходят этот участок по очереди. При повторном запросе уже оплаченная квитанция не приводит к новому списанию и новой записи outbox.

**Зачем нужна таблица outbox_events.** Если Kafka временно недоступна, сведения о состоявшейся оплате уже лежат в PostgreSQL рядом с квитанцией. Фоновая задача публикует событие после фиксации транзакции. Ответ клиенту и публикация независимы. Номер попытки передаётся в `attempt`, идентификатор события — в `eventId`. Portal использует его для защиты от повторного уведомления. Число попыток ограничено настройками Billing.

## Резервирование приставки

1. Billing активирует оплаченный пакет и возвращает предложение заказать приставку.
2. Клиент отдельно вызывает `POST /api/billing-accounts/{accountId}/packages/{packageId}/device-orders`.
3. Billing обращается в Warehouse с типом устройства и стабильным `requestId`.
4. Warehouse в своей транзакции проверяет повтор, выбирает свободное устройство и сохраняет резерв. Billing получает идентификатор резерва и серийный номер.

Если ответ потерялся, повтор с тем же идентификатором и типом возвращает существующий резерв. Если свободных устройств нет, клиент получает `409 NO_DEVICE_AVAILABLE`. Оплата пакета остаётся в силе.

## Обновление баланса в кабинете

```mermaid
sequenceDiagram
    participant C as Клиент
    participant P as Portal
    participant B as Billing
    participant K as Kafka
    C->>P: Открыть SSE /balance/updates
    C->>B: Пополнить счёт
    B->>K: billing.balance-refresh.v1 после коммита
    K->>P: accountId
    P-->>C: SSE balance-refresh
    C->>P: GET /balance
    P->>B: Прочитать актуальную сумму
    B-->>P: Баланс
    P-->>C: Баланс
```

Сигнал говорит, что сумму стоит перечитать. При потере сигнала клиент может повторить GET. В отличие от события оплаты, обновление экрана не требует долговременного хранения в outbox.