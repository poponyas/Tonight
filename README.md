<div align="center">
  <img src="assets/github/readme-banner.png" alt="Tonight — встречи по интересам" width="100%" />
</div>

# Tonight

**Встречи по интересам в твоём городе.** Tonight — Android-приложение, в котором можно найти компанию для прогулки, игры или другого занятия. Выбери встречу из ленты или создай свою, запишись и договорись с участниками в чате.

**[Скачать APK](https://github.com/poponyas/Tonight/releases/download/v1.0.0/Tonight.apk)** · Android 8.0+ · [Релизы](https://github.com/poponyas/Tonight/releases)

 [Локальный запуск](docs/getting-started.md) · [Документация](docs/README.md)

## Что можно делать

- Искать встречи по городу и категории и получать рекомендации по интересам.
- Создавать встречи, указывать место, время и количество участников.
- Записываться на встречу или вставать в очередь, если мест нет.
- Смотреть свои встречи и общаться с участниками в чате.

## Как устроен проект

| Часть | За что отвечает |
| --- | --- |
| [Android](docs/android.md) · Kotlin, Jetpack Compose | Лента, профиль, встречи и чат |
| [Go API](docs/backend.md) | Аккаунты, встречи, участие и статистика |
| [C++-сервис](docs/chat-service.md) · gRPC | Чат и ранжирование рекомендаций |
| [PostgreSQL](docs/database.md) | Данные, очередь ожидания, аудит и статистика |

Аватары хранятся в S3-совместимом SeaweedFS. Серверное окружение запускается через Docker Compose, HTTPS обеспечивает Caddy.

[Архитектура](docs/architecture.md) · [HTTP API](docs/api.md) · [Тестирование](docs/testing.md) · [Развёртывание](docs/deployment.md)

## Команда

Курсовой проект по дисциплине «Базы данных». [Команда и вклад участников](https://github.com/poponyas/Tonight/graphs/contributors).
