# PostgreSQL

PostgreSQL 18 используется как основное реляционное хранилище Tonight. Схема создаётся четырнадцатью последовательными парами миграций из [database/migrations/](../database/migrations/). В актуальной схеме 15 таблиц, два обычных представления и одно материализованное представление.

## ER-диаграмма

```mermaid
erDiagram
    users ||--o| profiles : "профиль"
    cities ||--o{ profiles : "город"
    users ||--o{ auth_sessions : "сессии"
    users ||--o| password_reset_attempts : "восстановление"
    categories ||--o{ interests : "категория"
    users ||--o{ user_interests : "выбирает"
    interests ||--o{ user_interests : "интерес"
    users ||--o{ activities : "организует"
    cities ||--o{ activities : "место"
    categories ||--o{ activities : "категория"
    activities ||--o{ activity_interests : "интересы"
    interests ||--o{ activity_interests : "интерес"
    users ||--o{ registrations : "участвует"
    activities ||--o{ registrations : "регистрации"
    users ||--o{ chat_messages : "отправляет"
    activities ||--o{ chat_messages : "комната"
    users ||--o{ idempotency_requests : "запросы"
    users o|--o{ audit_log : "актёр"
    registration_attempts {
        uuid id PK
        varchar email
        text token_hash UK
    }
```

Диаграмма показывает внешние ключи. `registration_attempts` существует до создания `users`, а ссылка `audit_log.entity_id` имеет логический смысл и определяется через `entity_type`.

## Таблицы

| Таблица | Первичный ключ | Назначение |
| --- | --- | --- |
| `users` | `id` (UUID) | Учётная запись, email, хеш пароля, роль и состояние удаления |
| `profiles` | `user_id` | Имя, описание, город и ключ аватара |
| `cities` | `id` | Название, регион и часовой пояс |
| `categories` | `id` | Категории интересов и встреч |
| `interests` | `id` | Интересы внутри категорий |
| `user_interests` | `(user_id, interest_id)` | Связь пользователей с интересами |
| `activities` | `id` | Организатор, категория, город, время, вместимость, отмена |
| `activity_interests` | `(activity_id, interest_id)` | Связь встреч с интересами |
| `registrations` | `id` | Эпизоды участия, подтверждение, очередь и отмена |
| `chat_messages` | `id` | Сообщения комнаты встречи |
| `auth_sessions` | `id` (UUID) | Хеш refresh-токена, сроки и отзыв сессии |
| `registration_attempts` | `id` (UUID) | Попытки регистрации до создания пользователя |
| `password_reset_attempts` | `id` (UUID) | Попытки восстановления пароля |
| `idempotency_requests` | `(user_id, operation, request_key)` | Схема хранения результатов идемпотентных операций |
| `audit_log` | `id` | Изменения встреч и регистраций |

Таблица `idempotency_requests` присутствует в миграции 005. В текущем коде API нет полного механизма записи и повтора ответов по ключу, поэтому её наличие само по себе не подтверждает поддержку идемпотентных запросов.

## Ограничения целостности

| Механизм | Что проверяет |
| --- | --- |
| `PRIMARY KEY`, `FOREIGN KEY` | Идентичность сущностей и корректность связей |
| `UNIQUE` | Уникальность email, справочных значений и токенов |
| `registrations_active_episode_unique` | Только одна активная регистрация конкретного пользователя на встречу |
| `CHECK` | Допустимые состояния, упорядоченность дат, положительная вместимость, причины отмены |
| Составные ключи | Неповторяемые связи пользователей и встреч с интересами |

Повторная запись после отмены создаёт новый эпизод. У пользователя может быть несколько исторических регистраций на одну встречу, но не несколько активных.

```mermaid
stateDiagram-v2
    [*] --> waitlisted
    [*] --> confirmed
    waitlisted --> confirmed: освободилось место
    waitlisted --> cancelled: отмена
    confirmed --> cancelled: отмена
    cancelled --> [*]
```

Операции с несколькими сущностями реализованы в транзакциях Go. Запись на встречу выполняется с блокировкой пользователя и встречи, затем проверяются расписание, доступные места и очередь. При освобождении места кандидат из очереди выбирается по `waitlisted_at, id`.

## Представления, функции, процедуры и триггеры

| Объект | Назначение | Миграция |
| --- | --- | --- |
| `activity_availability` | Число подтверждённых участников по встречам | [006](../database/migrations/006_activity_availability.up.sql) |
| `activity_waitlist` | Число ожидающих по встречам | [009](../database/migrations/009_activity_statistics.up.sql) |
| `daily_activity_stats` | Агрегаты по дню (UTC), городу и категории | [009](../database/migrations/009_activity_statistics.up.sql) |
| `refresh_daily_activity_stats()` | Обновление материализованного представления | [010](../database/migrations/010_refresh_activity_statistics.up.sql) |
| `has_user_schedule_conflict(...)` | Обнаружение пересечений активных регистраций | [012](../database/migrations/012_activity_functions.up.sql) |
| `get_activity_available_places(...)` | Число свободных мест, включая встречи без участников | [014](../database/migrations/014_fix_activity_available_places.up.sql) |
| `write_in_audit_log()` | Триггерная функция аудита для `activities` и `registrations` | [013](../database/migrations/013_trigger_for_audit_log.up.sql) |

Аудит сохраняет старое и новое состояние в JSONB, идентификатор объекта, операцию, время и актёра. Идентификатор актёра передаётся через параметр текущей транзакции `app.actor_id`.

## Права доступа

[app_role.sql](../database/security/app_role.sql) создаёт отдельные роли для Go API и C++-сервиса. Скрипт запрещает создание схем и объектов прикладными ролями, ограничивает привилегии таблиц и разрешает исполнение необходимых функций.

- Роль Go API работает с предметными таблицами, сессиями, статистикой и аудитом согласно выданным разрешениям.
- Роль C++-сервиса имеет `SELECT` и `INSERT` для `chat_messages` и право использования последовательности её идентификаторов.
- Миграции и начальное наполнение выполняются с полномочиями администратора БД.

## Миграции и наполнения

| Файл | Назначение |
| --- | --- |
| [001_auth_reference_data.sql](../database/seeds/001_auth_reference_data.sql) | Справочные данные |
| [generate_test_data.sql](../database/seeds/generate_test_data.sql) | Общий параметризованный генератор связанных записей |
| [seed_demo.sql](../database/seeds/seed_demo.sql) | Демонстрационный режим для всех городов и активных категорий |
| [seed_load.sql](../database/seeds/seed_load.sql) | Нагрузочный режим для всех городов и активных категорий |
| [validate_test_data.sql](../database/seeds/validate_test_data.sql) | Проверка целостности и распределения тестовых данных |
| [cities.csv](../database/seeds/cities.csv) | Исходный справочник городов |
| [validate_cities_csv.sql](../database/seeds/validate_cities_csv.sql) | Валидация импортируемого справочника |

Порядок миграции и настройки ролей приведён в [локальном запуске](getting-started.md). Команды и параметры наполнения описаны в [инструкции генератора](../database/seeds/README.md). Работа с производительностью и планами выполнения описана в [отдельном исследовании](performance.md).

[К документации](README.md)
