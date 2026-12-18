# C++-сервис чатов и рекомендаций

Сервис реализован на C++20 с использованием gRPC, Protocol Buffers, libpqxx, ICU и CMake. В рамках архитектуры Tonight с ним взаимодействует Go API.

## Компоненты

| Компонент | Назначение |
| --- | --- |
| [server.cpp](../services/chat/src/server.cpp) | gRPC-сервер, обработка подключения и сообщений |
| [ChatManager.cpp](../services/chat/src/ChatManager.cpp) | Комнаты, регистрации клиентов, синхронизация очередей, доставка событий |
| [ChatRepository.cpp](../services/chat/src/ChatRepository.cpp) | Сохранение и чтение истории из PostgreSQL |
| [ProfanityFilter.cpp](../services/chat/src/ProfanityFilter.cpp) | Словарь и нормализация текста через ICU |
| [RecommendationService.cpp](../services/chat/src/RecommendationService.cpp) | Ранжирование встреч |

## Чат встречи

`ChatService.Connect` — двунаправленный gRPC-поток, в котором первый этап клиента задаёт комнату и идентификатор пользователя. Сервис обрабатывает сообщения, проверяет их содержимое, сохраняет сообщение в БД, затем рассылает результат подключённым участникам комнаты.

Менеджер комнат использует синхронизацию через mutex и условные переменные. При переполнении очереди текущий поток закрывается. `GetHistory` загружает историю порциями с курсором `before_id`, лимитом, `has_more` и `next_before_id`.

Внешняя аутентификация и проверка доступа к встрече выполняются Go API. Контракт C++-сервиса: [chat.proto](../services/chat/proto/chat.proto).

## Рекомендации

`RecommendationService.Rank` принимает город, набор интересов пользователя, список кандидатов и лимит выдачи. Для каждого кандидата вычисляется число уникальных совпадающих интересов. Сортировка выполняется по трём критериям:

1. Совпадение города с городом пользователя.
2. Количество совпадающих интересов по убыванию.
3. Идентификатор встречи по возрастанию для однозначного порядка.

Ответ содержит идентификаторы встреч и число совпадений, а полные данные для UI формирует Go API. Контракт: [recommendation.proto](../services/chat/proto/recommendation.proto).

## Сборка

В составе проекта сервис собирается через Docker Compose:

```bash
docker compose build tonight-chat
```

[CMakeLists.txt](../services/chat/CMakeLists.txt) содержит цели `chat_server`, `chat_client`, `db_test`. Источники protobuf генерируются при сборке CMake. Сервис использует `DATABASE_URL` и `CHAT_ADDRESS`, для локального окружения адрес по умолчанию задаёт Compose.

[К документации](README.md)
