# Локальный запуск

## Требования

- Git и Docker с Docker Compose.
- Go 1.27.1 для запуска API из исходников.
- Android Studio с Android SDK 37 и совместимым JDK для сборки Android.
- Почтовый сервер с поддержкой SMTP over TLS для регистрации и восстановления пароля.

## 1. Получение исходников

```bash
git clone https://github.com/poponyas/Tonight.git
cd Tonight
cp .env.example .env
```

В Windows PowerShell используйте `Copy-Item .env.example .env`. Команды Docker выполняются из корня репозитория.

## 2. Настройка окружения

Заполните [.env.example](../.env.example), скопированный в `.env`, собственными локальными параметрами. Для `JWT_SECRET` требуется значение длиной не менее 32 байт. `REGISTRATION_CODE` должен быть строкой Base64, кодирующей не менее 32 случайных байт.

| Переменные | Назначение |
| --- | --- |
| `POSTGRES_*` | База и административная роль для миграций |
| `APP_POSTGRES_*`, `CHAT_POSTGRES_*` | Прикладные роли Go и C++ |
| `TEST_POSTGRES_*`, `TEST_APP_POSTGRES_*`, `TEST_CHAT_POSTGRES_*` | Отдельная тестовая база и её роли |
| `JWT_SECRET`, `JWT_ACCESS_TTL` | Подпись и время жизни access-токена |
| `REGISTRATION_CODE` | Секрет для хеширования кодов подтверждения |
| `SMTP_*` | Почтовый сервер, отправитель и учётные данные |
| `S3_*` | Хранилище аватаров и адрес для подписанных ссылок |
| `HTTP_ADDR`, `RECOMMENDATION_GRPC_ADDR` | Адреса API и gRPC |

Для генерации независимых значений обоих секретов можно дважды выполнить `openssl rand -base64 32`. В PowerShell 7 используйте `[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))`.

Заполните также пароли тестовых ролей, даже если на этом этапе тесты не запускаются: Compose выполняет интерполяцию конфигурации до выбора сервисов. Файл `.env` исключён из Git.

Для Android-эмулятора задайте `S3_PUBLIC_ENDPOINT=http://10.0.2.2:8333`. Go обращается к хранилищу через `S3_ENDPOINT=http://127.0.0.1:8333`, а Android получает доступный ему URL.

Проверьте конфигурацию:

```bash
docker compose config --quiet
```

## 3. База данных и API

```bash
docker compose up -d --wait tonight-postgres tonight-s3
docker compose --profile tools run --rm migrate up
docker compose --profile tools run --rm db-security
docker compose exec -T tonight-postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1 -f /seeds/001_auth_reference_data.sql'
docker compose up -d tonight-chat
go run ./cmd/tonight
```

Последняя команда запускает HTTP API на переднем плане. Серверный лог доступен в терминале и каталоге, указанном в `LOGGER_FOLDER`.

| Сервис | Локальный адрес при настройках шаблона |
| --- | --- |
| Go API | `127.0.0.1:8080` |
| PostgreSQL | `127.0.0.1:5433` |
| PostgreSQL для тестов | `127.0.0.1:5434` |
| S3 | `127.0.0.1:8333` |
| gRPC | `127.0.0.1:50051` |

Проверка из другого терминала:

```bash
curl -i http://127.0.0.1:8080/healthz
curl 'http://127.0.0.1:8080/api/v1/cities?limit=5'
```

При доступной PostgreSQL healthcheck отвечает HTTP 204. В PowerShell используйте `curl.exe` при наличии одноимённого псевдонима.

## 4. Android

Запустите эмулятор в Android Studio. Из каталога `android/` выполните:

```bash
./gradlew :app:installDebug -Ptonight.debugApiBaseUrl=http://10.0.2.2:8080/api/v1/
```

PowerShell:

```powershell
.\gradlew.bat :app:installDebug '-Ptonight.debugApiBaseUrl=http://10.0.2.2:8080/api/v1/'
```

Для реального телефона адрес API и подписанных ссылок должен быть доступен непосредственно устройству. При USB-подключении можно использовать `adb reverse tcp:8080 tcp:8080` и `adb reverse tcp:8333 tcp:8333`, а затем настроить соответствующие адреса через `127.0.0.1` на телефоне.

## 5. Остановка окружения

Остановите Go API через Ctrl+C. Из корня репозитория выполните `docker compose down`. Именованные тома PostgreSQL и SeaweedFS сохраняются.

Дополнительные команды миграций, тестирования и обновления статистики находятся в [Makefile](../Makefile).

[К документации](README.md)
