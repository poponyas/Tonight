# HTTP API

Полная спецификация API: [openapi.yaml](../openapi.yaml) (OpenAPI 3.0.3). Она содержит модели, параметры, коды ответов, ошибки и описание WebSocket-событий. Этот документ служит навигацией по контракту.

Базовый путь — `/api/v1`. Локальный адрес — `http://127.0.0.1:8080/api/v1/` при конфигурации из `.env.example`.

## Аутентификация

Авторизованные запросы передают `Authorization: Bearer <access_token>`. Срок действия access-токена и возможность обновления проверяются сервером. Для регистрации, входа, восстановления пароля и чтения справочников предусмотрены публичные маршруты.

| Метод и путь | Назначение |
| --- | --- |
| `POST /auth/registration/start` | Создание попытки регистрации |
| `POST /auth/registration/verify` | Подтверждение почты |
| `POST /auth/registration/resend` | Повторная отправка кода |
| `POST /auth/registration/complete` | Завершение регистрации |
| `POST /auth/login` | Вход |
| `GET /auth/session` | Проверка текущей сессии |
| `POST /auth/refresh` | Обновление токенов |
| `POST /auth/logout` | Завершение сессии |
| `POST /auth/password-reset/start` | Запрос восстановления пароля |
| `POST /auth/password-reset/complete` | Установка нового пароля |

## Справочники и профиль

| Метод и путь | Назначение |
| --- | --- |
| `GET /cities` | Поиск и получение городов |
| `GET /categories` | Список категорий |
| `GET /interests` | Список интересов категории |
| `GET /profile` · `PATCH /profile` | Чтение и редактирование собственного профиля |
| `GET /profiles/{user_id}` | Доступный профиль пользователя |
| `PUT /profile/interests` | Обновление интересов |
| `PUT /profile/avatar` · `DELETE /profile/avatar` | Управление аватаром |
| `DELETE /profile/account` | Удаление аккаунта |

## Встречи, участие и статистика

| Метод и путь | Назначение |
| --- | --- |
| `GET /activities` · `POST /activities` | Получение списка и создание встречи |
| `GET /activities/available` | Доступные встречи |
| `GET /activities/recommended` | Рекомендации |
| `GET /activities/{activity_id}` | Карточка встречи |
| `PATCH /activities/{activity_id}` · `DELETE /activities/{activity_id}` | Изменение и отмена |
| `POST /activities/{activity_id}/registrations` | Запись или очередь ожидания |
| `DELETE /activities/{activity_id}/registrations/me` | Отмена участия |
| `GET /activities/{activity_id}/participants` | Подтверждённые участники |
| `GET /activities/me` | Собственные встречи |
| `GET /activities/statistics/categories` · `GET /activities/me/statistics` | Статистика |
| `GET /admin/statistics` · `GET /admin/statistics/waitlist` | Административная аналитика |

## Чат

- `GET /activities/{activity_id}/chat/messages` — история сообщений с пагинацией.
- `GET /activities/{activity_id}/chat/ws` — WebSocket-подключение к комнате встречи.

При HTTPS используется `wss`. Токен передаётся в заголовке начального HTTP-запроса. После обновления токена клиент открывает новое WebSocket-подключение. Проверка доступа выполняется Go API, обмен событиями с C++-сервисом идёт через gRPC.

Пример сообщения, отправляемого клиентом:

```json
{"text":"Всем привет!"}
```

Схемы входящих и исходящих сообщений определены в `x-websocket` у маршрута WebSocket в OpenAPI.

## Пример вызова публичного маршрута

```bash
curl 'http://127.0.0.1:8080/api/v1/cities?limit=5&offset=0'
```

Ответ — массив городов с `id`, `name`, `region_name` и `time_zone`. Точный набор полей и кодов ошибок для остальных маршрутов следует смотреть в спецификации.

[К документации](README.md)
