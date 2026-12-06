# Telecom Billing

Учебный backend мобильного оператора по мотивам Service Delivery Platform и Real-time Billing. Целевая модель охватывает регистрацию абонентов, ведение баланса и кредитного лимита, выставление и оплату квитанций, подключение и отключение дополнительных услуг. Стоимость услуг задаётся на уровне пакета. Для отдельного базового тарифа и тарификации звонков или трафика потребуется расширить модель.

Стек проекта — Kotlin, Java 21, Maven, Spring Boot, Spring Web MVC, нативный Hibernate ORM, PostgreSQL и Liquibase. Работа с приложением предполагается через REST API.

## Целевая схема PostgreSQL

| Таблица | Поля и ограничения | Назначение |
| --- | --- | --- |
| `subscribers` | `id` PK, `phone_number` UNIQUE, `last_name` NOT NULL, `first_name` NOT NULL, `status` | Абоненты мобильного оператора |
| `billing_account` | `id` PK, `subscriber_id` FK NOT NULL UNIQUE, `balance`, `credit_limit` | Основной лицевой счёт абонента |
| `invoices` | `invoice_id` PK, `account_id` FK NOT NULL, `amount`, `billing_month`, `is_paid` | Квитанции на оплату с фиксированной суммой |
| `telecom_packages` | `pkg_id` PK, `title`, `monthly_fee` | Справочник пакетов, например «Роуминг» |
| `account_packages` | `account_id` FK, `pkg_id` FK, `active`, nullable `activated_at`; составной PK `(account_id, pkg_id)` | Состояние подключения и время последней активации |

```mermaid
erDiagram
    subscribers ||..o| billing_account : has
    billing_account ||..o{ invoices : receives
    billing_account ||--o{ account_packages : activates
    telecom_packages ||--o{ account_packages : appears_in
```

- **Абонент ↔ лицевой счёт (1:1).** Поле `billing_account.subscriber_id` ссылается на `subscribers.id`. Связью `@OneToOne` владеет `BillingAccount`. Каждый счёт имеет владельца, а абонент может существовать без счёта. Ограничение UNIQUE допускает максимум один счёт на абонента.
- **Лицевой счёт → квитанции (1:N).** Внешний ключ `invoices.account_id` соответствует `Invoice.account` с `@ManyToOne`. Коллекция `BillingAccount.invoices` использует `@OneToMany(mappedBy = "account")`. У счёта может быть несколько квитанций за один месяц, поэтому пара `(account_id, billing_month)` без ограничения UNIQUE.
- **Лицевые счета ↔ пакеты.** `BillingAccount` управляет коллекцией `AccountPackage`. Составной ключ оставляет одну строку на пару счёт–пакет. Отключение сохраняет строку и время последней активации. Удаление счёта убирает его связи.

## Бизнес-правила и практика Hibernate

- Регистрация через `POST /api/subscribers` в одной транзакции сохраняет абонента и открывает ему лицевой счёт с нулевым балансом и кредитным лимитом. В POST и PUT поля `lastName` и `firstName` обязательны, каждое длиной до 255. Ответы GET, POST и PUT возвращают оба поля.
- `DELETE /api/subscribers/{id}` в одной транзакции удаляет абонента, его счёт без квитанций и подключения этого счёта. Если есть квитанции, возвращает `409 Conflict` и сохраняет записи. При удалении возвращает `200 OK` с сообщением «Абонент удалён», при отсутствии записи — `200 OK` с сообщением «Абонент не найден».
- При оплате блокируй лицевой счёт, проверяй принадлежность квитанции и признак оплаты, затем списывай сумму и выставляй `is_paid` в той же транзакции. Оплата допустима при `balance - amount >= -credit_limit`. Для денежных значений используй BigDecimal и PostgreSQL numeric.
- Приложение хранит денежные значения в `BigDecimal`. При сохранении масштаб и допустимый диапазон определяет PostgreSQL через `numeric(19,2)`.
- Отключение пакета меняет `active` на `false`. Общий пакет, подключения других счетов и выставленные квитанции сохраняются.
- Удаление связанных квитанций через REMOVE и orphanRemoval проверяй на одноразовой тестовой БД. В рабочем сценарии сохраняй историю начислений.
- В отдельной Hibernate Session сравни `flush() → rollback()` и `flush() → commit()`. После каждого опыта перечитай баланс и квитанцию в новой сессии.

## Структура и состояние проекта

| Пакет | Назначение |
| --- | --- |
| `subscriber` | Абоненты и регистрация |
| `account` | Лицевые счета, операции с балансом, квитанции и подключение услуг |
| `packagecatalog` | Справочник пакетов и цены |
| `support.web` | Обработка ошибок HTTP |

Внутри бизнес-пакетов `api` отвечает за HTTP, `application` — за сценарии и транзакции, `domain` — за сущности и бизнес-правила, `persistence` — за репозитории.

В коде реализованы HTTP-операции с абонентами и каталогом пакетов, пополнение и изменение кредитного лимита, разовое выставление и оплата квитанций.

## Подключения и квитанции

```http
PUT /api/billing-accounts/42/packages/1
Content-Type: application/json

{"active":true}
```

Для отключения передайте `{"active":false}`. Ответ `200 OK` содержит `accountId`, `packageId` и `active`. Переключение не меняет баланс.

```http
POST /api/billing-accounts/42/package-invoices
Content-Type: application/json

{"packageIds":[1,2]}
```

При положительной сумме ответ `201 Created` содержит неоплаченную квитанцию за текущий месяц UTC. Если все выбранные пакеты бесплатны, ответ `200 OK` содержит `invoice: null`. В обоих случаях `connectedPackageIds` пуст, а квитанция хранит только общую сумму. Повтор платного запроса может выставить ещё одну квитанцию.

```http
POST /api/billing-accounts/42/invoices/17/pay
```

Оплата возвращает `200 OK` с квитанцией и `paid: true`. В одной транзакции сумма списывается со счёта и фиксируется оплата. Повторная оплата возвращает тот же результат. При недостатке средств операция возвращает `409 Conflict`. Статус подключений меняется через PUT.

## Нативный Hibernate

Spring создаёт нативную `SessionFactory` из `DataSource` после Liquibase. `LocalSessionFactoryBuilder.scanPackages(...)` находит аннотированные сущности в пакете приложения и его подпакетах. `Subscriber`, `BillingAccount`, `Invoice` и `TelecomPackage` используют аннотации Jakarta Persistence и доступ к полям. Hibernate проверяет схему в режиме `validate`. Сервис задаёт границу транзакции через `fromTransaction` или `inTransaction`, а репозиторий работает с переданной `Session` и HQL.

## Локальный запуск

Для запуска нужны JDK 21, Maven и Docker с Compose.

```powershell
docker compose up -d --wait
mvn spring-boot:run
```

По умолчанию PostgreSQL доступен на 127.0.0.1:5433, имя базы telecom_billing, пользователь и пароль telecom. При изменении TELECOM_DB_PORT задай соответствующий порт в TELECOM_DB_URL. Данные хранятся в именованном томе postgres-data.

Точка входа Liquibase — `src/main/resources/db/changelog/db.changelog-master.xml`. Он подключает базовую схему 001–005 и опциональные демоданные 006. PostgreSQL требует неотрицательный кредитный лимит и баланс не ниже отрицательного лимита, запрещая `NaN` в обоих полях. Обязательное поле `subscribers.status` по умолчанию равно пустой строке, а `account_packages.active` — `false`. Для первого запуска базовой цепочки требуется пустая БД. После применения changelog оформляйте изменения новыми changeset. Hibernate проверяет схему в режиме `validate` после Liquibase.

Обычный запуск пропускает демонстрационные данные. Чтобы явно загрузить их в локальную БД, запустите приложение с контекстом `demo`:

```powershell
$env:SPRING_LIQUIBASE_CONTEXTS = "demo"
mvn spring-boot:run
```

Фиксированные отрицательные ID демо-записей оставляют обычную последовательность ID свободной. При повторном запуске Liquibase пропускает уже выполненный changeset.
