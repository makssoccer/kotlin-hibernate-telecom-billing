# Telecom Billing

![Kotlin](https://img.shields.io/badge/Kotlin-JVM-7F52FF) ![JDK](https://img.shields.io/badge/JDK-21-245680) ![Spring Boot](https://img.shields.io/badge/Spring_Boot-4-397720) ![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-336791) ![Kafka](https://img.shields.io/badge/Apache_Kafka-KRaft-252525)

Учебная система мобильного оператора на Kotlin. Абонент подключает пакет, оплачивает квитанцию и получает уведомление. Если для пакета нужна приставка, её можно заказать со склада. На этом примере проект показывает, как разделить работу между транзакцией Hibernate, синхронным REST-запросом и доставкой события через Kafka.

[Запуск](#локальный-запуск) · [Проверка](#проверка-без-изменения-данных) · [Сценарии и границы транзакций](docs/architecture/README.md) · [Postman](postman/telecom-local.postman_collection.json)

## Четыре независимых приложения

| Сервис и документация | HTTP | Зона ответственности | Инфраструктура |
|---|---:|---|---|
| [API Gateway](api-gateway/README.md) | 8090 | Два маршрута чтения каталога, таймауты и Circuit Breaker | Без базы данных |
| [Telecom Billing](telecom-billing/README.md) | 8080 | Абоненты, счета, каталог, подключения, квитанции и оплата | PostgreSQL 5433 |
| [Warehouse](warehouse-service/README.md) | 8081 | Устройства, остатки и резервы | PostgreSQL 5434 |
| [Subscriber Portal](subscriber-portal-service/README.md) | 8082 | Уведомления, аудит доставки, обновление баланса через SSE | PostgreSQL 5435, Kafka 9092 |

```mermaid
flowchart LR
    Client[Postman] -->|GET каталога| GW[API Gateway]
    GW -->|REST| B[Telecom Billing]
    Client -->|Счета и платежи| B
    B -->|Резервирование| W[Warehouse]
    Client -->|Баланс и уведомления| P[Subscriber Portal]
    P -->|GET баланса| B
    B -->|Оплата и обновление баланса| K[Kafka]
    K -->|События| P
    P -->|Результат обработки| K
    K -->|Подтверждение| B
    P -->|SSE| Client
    B --- DB1[(Billing DB)]
    W --- DB2[(Warehouse DB)]
    P --- DB3[(Portal DB)]
```

> Версия для локальной разработки. Через Gateway доступны только два GET каталога. Остальные операции вызываются напрямую на портах сервисов. Пользовательской авторизации пока нет. Не открывайте эти порты в публичную сеть.

## Локальный запуск

Понадобятся JDK 21, Docker с Compose и свободные порты из таблицы. Каждый каталог сервиса содержит собственные `pom.xml` и Maven Wrapper. Первый запуск Maven и Docker требует доступа к зависимостям и образам.

### 1. Поднять базы данных и Kafka

Из корня репозитория в PowerShell или Bash выполните команды по очереди.

```bash
docker compose -f telecom-billing/compose.yml up -d --wait
docker compose -f warehouse-service/compose.yml up -d --wait
docker compose -f subscriber-portal-service/compose.yml up -d --wait
```

PostgreSQL хранит данные в именованных томах. Схемы создаёт Liquibase при запуске приложений, затем Hibernate проверяет соответствие маппингов. В обычном режиме Billing загружает демонстрационные счета, в том числе `-7201`.

### 2. Настроить чтение каталога

Создайте за пределами репозитория файл `~/.telecom-billing/gateway.properties`. В Windows это `%USERPROFILE%\.telecom-billing\gateway.properties`. Добавьте одну строку, заменив пример собственным случайным значением без запятых.

```properties
telecom.gateway.key=<ваш-локальный-ключ>
```

Одинаковое значение должны получить Billing и Gateway. Вместо файла можно задать обоим процессам `TELECOM_GATEWAY_KEY`. Клиенту этот ключ не нужен. Если ключ не задан, чтение каталога вернёт `403`. [Как устроена проверка](api-gateway/README.md).

### 3. Запустить приложения

Откройте корень в IntelliJ IDEA и подключите четыре `pom.xml` как Maven-проекты. Используйте JDK 21. Для запуска из терминала откройте четыре вкладки в корне, по одной на строку.

| Класс в IDEA | Команда в PowerShell |
|---|---|
| `WarehouseServiceApplication` | `cd warehouse-service; .\mvnw.cmd spring-boot:run` |
| `SubscriberPortalApplication` | `cd subscriber-portal-service; .\mvnw.cmd spring-boot:run` |
| `TelecomBillingApplication` | `cd telecom-billing; .\mvnw.cmd spring-boot:run` |
| `ApiGatewayApplication` | `cd api-gateway; .\mvnw.cmd spring-boot:run` |

В Bash перейдите в каталог соответствующего приложения и выполните `bash ./mvnw spring-boot:run`. Для проверки компиляции достаточно цели `compile`.

## Проверка без изменения данных

Импортируйте [коллекцию Postman](postman/telecom-local.postman_collection.json) или выполните запросы в терминале. В Windows PowerShell используйте `curl.exe` вместо `curl`.

```bash
curl -i http://localhost:8090/api/telecom-packages
curl -i http://localhost:8080/api/billing-accounts/-7201/balance
curl -i "http://localhost:8081/api/devices/availability?type=IPTV_STB"
curl -i http://localhost:8082/api/portal/accounts/-7201/balance
curl -i http://localhost:8082/api/portal/accounts/-7201/notifications
```

При штатном запуске все пять запросов возвращают `200`. Сравните баланс в Billing и Portal для одного счёта. Пустой список уведомлений до первой оплаты допустим. Если Gateway вернул `503`, проверьте доступность Billing и состояние Circuit Breaker.

## Что изучить в коде

- [Оплата и блокировки](telecom-billing/src/main/kotlin/study/telecom/telecom_billing/account/application/InvoiceService.kt) — как сохранить оплату и событие outbox в одной транзакции.
- [Повторный заказ](warehouse-service/src/main/kotlin/study/telecom/warehouse/reservation/application/ReservationService.kt) — как один `requestId` защищает от двойного резервирования.
- [Обработка событий](subscriber-portal-service/src/main/kotlin/study/telecom/subscriber_portal/notification/integration/InvoicePaidListener.kt) — как Portal распознаёт повторную доставку.
- [Защита от сбоев](api-gateway/src/main/kotlin/study/telecom/api_gateway/configuration/BillingRoutes.kt) — когда Gateway временно прекращает обращения к Billing.

## Остановка

Остановите приложения, затем выполните команды из корня. Именованные тома с данными сохранятся.

```bash
docker compose -f subscriber-portal-service/compose.yml stop
docker compose -f warehouse-service/compose.yml stop
docker compose -f telecom-billing/compose.yml stop
```

## Roadmap

- [ ] Подключить Keycloak и Spring Security, проверять права на операции и принадлежность счёта.
- [ ] Расширить маршрутизацию Gateway на остальные публичные REST-операции.
- [ ] Вынести общую конфигурацию безопасности сервисов в Spring Boot Starter.