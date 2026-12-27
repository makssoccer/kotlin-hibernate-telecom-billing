# Warehouse Service

[Все сервисы и запуск](../README.md) · [Контроллер устройств](src/main/kotlin/study/telecom/warehouse/device/api/DeviceController.kt) · [Резервирование](src/main/kotlin/study/telecom/warehouse/reservation/application/ReservationService.kt)

Склад хранит устройства, выбирает свободную приставку нужного типа и закрепляет её за заказом Billing. HTTP-порт `8081`, база `warehouse` на `127.0.0.1:5434`. Если меняете `WAREHOUSE_DB_PASSWORD`, передайте одно значение в Compose и приложение.

## Запуск из каталога warehouse-service

```powershell
docker compose up -d --wait
.\mvnw.cmd spring-boot:run
```

## HTTP API

| Метод и путь | Действие |
|---|---|
| `GET /api/devices` | Список устройств |
| `GET /api/devices/availability?type=IPTV_STB` | Остаток свободных приставок типа IPTV |
| `GET /api/devices/{id}` | Одно устройство |
| `POST /api/devices` | Добавить устройство с уникальным серийным номером |
| `PUT /api/devices/{id}`, `DELETE /api/devices/{id}` | Изменить или удалить устройство |
| `POST /api/reservations` | Зарезервировать устройство по типу и идентификатору запроса |

Примеры ниже меняют данные локальной базы. В Postman укажите `Content-Type: application/json`. Сначала добавьте устройство через `POST /api/devices`.

```json
{"serialNumber":"DEMO-IPTV-001","type":"IPTV_STB"}
```

Затем дважды отправьте одинаковое тело на `POST /api/reservations`.

```json
{"requestId":"bcb9c561-126d-435b-91ae-7ddac5fc3434","deviceType":"IPTV_STB"}
```

Оба ответа должны содержать один и тот же резерв. Замена типа при прежнем `requestId` приводит к конфликту. Если для нового заказа нет устройства, склад возвращает `409` с кодом `NO_DEVICE_AVAILABLE`.

Возможные типы указаны в [DeviceType.kt](src/main/kotlin/study/telecom/warehouse/device/domain/DeviceType.kt).