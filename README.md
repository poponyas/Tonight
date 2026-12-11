# Tonight

## Рекомендации встреч

`GET /api/v1/activities/recommended?limit=6` принимает обычный Bearer-токен.
Go загружает профиль и доступные встречи из PostgreSQL и вызывает gRPC-метод
`recommendation.RecommendationService/Rank`. C++ ранжирует встречи, а Go возвращает
карточки в полученном порядке с полем `matched_interest_count`.

В локальной разработке пересоберите сервис командой
`docker compose up -d --build tonight-chat`. Go по умолчанию подключается к
`127.0.0.1:50051`. Если Go запущен в той же сети Docker Compose, задайте
`RECOMMENDATION_GRPC_ADDR=tonight-chat:50051`. gRPC использует внутреннее соединение.

После изменения `services/chat/proto/recommendation.proto` обновите Go-код из корня:

```sh
protoc -I services/chat/proto \
  --go_out=. --go_opt=module=github.com/poponyas/Tonight \
  --go-grpc_out=. --go-grpc_opt=module=github.com/poponyas/Tonight \
  services/chat/proto/recommendation.proto
```

Команда использует `protoc-gen-go` v1.36.11 и `protoc-gen-go-grpc` v1.6.1.
