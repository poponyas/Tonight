STEPS ?= 1
NAME ?= init

.PHONY: env-up env-down migrate-create migrate-up migrate-down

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