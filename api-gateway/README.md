# API Gateway

[Все сервисы и запуск](../README.md) · [Маршруты в Kotlin](src/main/kotlin/study/telecom/api_gateway/configuration/BillingRoutes.kt) · [Настройки](src/main/resources/application.properties)

Spring Cloud Gateway Server Web MVC принимает запросы на `8090` и проксирует их в Billing. В этой версии доступны два маршрута.

| Метод и путь | Результат |
|---|---|
| `GET /api/telecom-packages` | Каталог пакетов |
| `GET /api/telecom-packages/{id}` | Один пакет по ID |

## Запуск

1. Запустите Billing и его зависимости по [общей инструкции](../README.md#локальный-запуск).
2. Укажите одинаковый `telecom.gateway.key` для Gateway и Billing. Gateway заменяет клиентский `X-Gateway-Key` собственным значением, при пустой настройке удаляет заголовок. Billing проверяет ключ при чтении каталога, включая HEAD.
3. Из каталога `api-gateway` выполните `.\mvnw.cmd spring-boot:run`. Для проверки вызовите `curl.exe -i http://localhost:8090/api/telecom-packages`.

Адрес Billing задаётся через `gateway.services.billing.url`. По умолчанию это `http://localhost:8080`. Прямой вызов GET каталога без корректного ключа вернёт `403`. Остальные операции Billing этим ключом не защищены.

## Отказы

Ответы Billing сохраняют статус и тело. Для двух маршрутов действует общий Circuit Breaker. Три подряд неудачных ответа уровня 5xx открывают его на 30 секунд. После паузы допускается один пробный вызов. Ответы 4xx не учитываются как сбои.

| Статус | Где искать причину |
|---|---|
| `403` | Сверить наличие и совпадение ключей в обоих процессах |
| `503` | Проверить доступность Billing и состояние Circuit Breaker |
| `504` | Проверить время ответа Billing. Таймаут чтения по умолчанию 5 секунд |