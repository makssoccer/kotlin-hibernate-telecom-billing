# Subscriber Portal Service

[Все сервисы и запуск](../README.md) · [Потоки событий](../docs/architecture/README.md) · [Настройки](src/main/resources/application.properties)

Команды выполняются из каталога `subscriber-portal-service`. Приложение можно запустить командой `.\mvnw.cmd spring-boot:run`. Для примеров на демоданных замените `42` на `-7201`. Запросы к кабинету идут на порт `8082`, пополнение счёта — на порт Billing `8080`.

Кабинет показывает уведомления об оплате квитанций из Telecom Billing. Liquibase создаёт схему, нативный Hibernate проверяет её при запуске и управляет транзакциями уведомлений.

1. Запустите инфраструктуру командой `docker compose up -d`. Для уже запущенного брокера примените обновлённый Compose этой же командой, сохранив том Kafka. Compose запускает PostgreSQL с базой `subscriber_portal` на `127.0.0.1:5435` и Kafka KRaft на `127.0.0.1:9092`.
2. В IntelliJ с JDK 21 запустите `SubscriberPortalApplication` и `TelecomBillingApplication`. Кабинет слушает `8082`. Telecom использует свою БД, отдельно от кабинета.
3. Оплатите квитанцию в Telecom Billing и запросите уведомления.

```http
GET /api/portal/accounts/42/notifications
```

Ответ `200 OK` возвращает массив с полями `eventId`, `invoiceId`, `paidAt` и `message`. Для счёта без уведомлений возвращается `[]`.

Топик `billing.invoice-paid.v1` содержит JSON `{accountId, invoiceId, paidAt}` со строковым ключом `accountId`. Обязательные заголовки `eventId` (UUID) и `attempt` (положительное целое) передаются байтами UTF-8. Если заголовок отсутствует или некорректен, кабинет сохраняет ошибку в аудите и пропускает доставку без ответа в Telecom.

Кабинет отправляет `{status, errorCode, errorMessage}` в `billing.invoice-paid-result.v1` без ключа, с теми же заголовками `eventId` и `attempt`. Сохранение и повтор уже сохранённого `eventId` дают `SUCCESS`. При валидных заголовках ошибки чтения JSON, проверки данных и записи в базу дают `FAILED` с причиной. Таблица `kafka_message_audit` хранит координаты и результат каждой доставки (`SUCCESS`, `DUPLICATE` или `FAILED`) без тела сообщения.

При сбое отправки ответа кабинет пишет ошибку в журнал. Повторы обработки и отправки ответа отключены. Группа `portal-notifications` фиксирует смещение после возврата из обработчика. Аварийное завершение до фиксации смещения допускает повторную доставку, уникальный `eventId` защищает от дублирования уведомлений.

Адрес брокера и топик можно задать одинаково в обоих приложениях через `KAFKA_BOOTSTRAP_SERVERS` и `BILLING_INVOICE_PAID_TOPIC`. Настройки кабинета `PORTAL_PORT`, `PORTAL_DB_URL`, `PORTAL_DB_USER` и `PORTAL_DB_PASSWORD` описаны в `src/main/resources/application.properties`. Порты инфраструктуры задаются через `PORTAL_DB_PORT` и `PORTAL_KAFKA_PORT`.

## Обновление баланса

В одном терминале откройте SSE для своего счёта.

```bash
curl -N http://localhost:8082/api/portal/accounts/42/balance/updates
```

После пополнения через `POST /api/billing-accounts/42/top-up` сигнал `balance-refresh` предлагает перечитать сумму.

```bash
curl http://localhost:8082/api/portal/accounts/42/balance
```

Kafka и SSE содержат только `accountId`. Если сигнал потерян, GET всё равно вернёт сохранённый баланс. Адрес Telecom задаётся через `PORTAL_BILLING_BASE_URL`, по умолчанию `http://127.0.0.1:8080`. Для обоих приложений топик можно задать через `BILLING_BALANCE_REFRESH_TOPIC`, по умолчанию `billing.balance-refresh.v1`.
