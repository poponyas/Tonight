STEPS ?= 1
NAME ?= init

.PHONY: env-up env-down migrate-create migrate-up migrate-down seed generate-chat

env-up:
	@docker compose up -d

env-down:
	@docker compose down

migrate-create:
	@docker compose run --rm --no-deps --entrypoint migrate migrate \
		-create -ext sql -dir /migrations -seq $(NAME)

migrate-up:
	@docker compose run --rm migrate up

migrate-down:
	@docker compose run --rm migrate down $(STEPS)

seed:
	@docker compose exec -T tonight-postgres \
		sh -c 'psql -U "$$POSTGRES_USER" -d "$$POSTGRES_DB" -v ON_ERROR_STOP=1 -f /seeds/001_auth_reference_data.sql'

generate-chat:
	@mkdir -p internal/feature/chat/chatpb
	protoc --proto_path=services/chat/proto \
		--go_out=internal/feature/chat/chatpb \
		--go_opt=paths=source_relative \
		--go-grpc_out=internal/feature/chat/chatpb \
		--go-grpc_opt=paths=source_relative \
		chat.proto

.PHONY: run

run: env-up
	go run ./cmd/tonight

.PHONY: refresh-activity-stats

refresh-activity-stats:
	@docker compose exec -T tonight-postgres \
		sh -c 'psql -U "$$POSTGRES_USER" -d "$$POSTGRES_DB" -v ON_ERROR_STOP=1 -c "CALL refresh_daily_activity_stats();"'
