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

## Дополнительные настройки

Если в пароле БД есть специальные символы, задайте корректно URL-кодированный DSN через соответствующую переменную `*_DATABASE_URL`.

<details>
<summary><strong>Как выбрать SMTP-режим</strong></summary>

| Режим | Настройка | Как устанавливается соединение |
| --- | --- | --- |
| Implicit TLS | `SMTP_TLS_MODE=ssl` | TLS включается сразу; обычно используется порт `465` |
| STARTTLS | `SMTP_TLS_MODE=starttls` | SMTP-соединение обязательно переводится на TLS до авторизации |

Например, для Mail.ru с STARTTLS:

```dotenv
SMTP_HOST=smtp.mail.ru
SMTP_PORT=2525
SMTP_TLS_MODE=starttls
SMTP_USER=your-account@mail.ru
SMTP_PASSWORD='your-app-password'
SMTP_FROM=your-account@mail.ru
```

Используйте пароль приложения, если этого требует провайдер. Значение с `$` заключайте в одинарные кавычки, чтобы Compose не подставлял переменные. В Compose нет почтовой заглушки: для получения кодов регистрации и восстановления нужен рабочий SMTP.

</details>

### Make и сборка Android

C++-сервис собирается внутри Docker. Если изменили его исходники, выполните `docker compose up -d --build tonight-chat`. Для первого запуска через Make можно использовать `make db-security` и `make seed` вместо одноимённых шагов настройки БД и загрузки справочников выше. Для обычного запуска после первого заполнения справочников подходит `make run`.

Для Android используйте JDK 17 или совместимый JDK Android Studio, Android SDK Platform 37 и Build Tools 36.0.0. Чтобы собрать APK для разработки без установки, замените `installDebug` на `assembleDebug`. Результат: `android/app/build/outputs/apk/debug/app-debug.apk`.

Локальный URL для стандартного порта API: `http://10.0.2.2:8080/api/v1/`. В `android/gradle.properties` может быть настроен другой порт, поэтому в примерах выше URL передаётся явно. Для готового HTTPS-сервера передайте его публичный URL через `-Ptonight.debugApiBaseUrl=https://api.example.ru/api/v1/`; путь должен оканчиваться на `/api/v1/`.

## Если что-то не запускается

| Симптом | Что проверить |
| --- | --- |
| Compose сообщает `Set … in .env` | Заполнены ли S3-ключи, пароли Go/C++ и тестовых ролей |
| API недоступен на `8080` | Запущен ли Go-процесс; в локальном Compose его нет |
| Лента и справочники пусты | Выполнен ли `make seed`; встречи после этого нужно создать самостоятельно |
| Android не видит локальный API | Адрес `10.0.2.2:8080` для эмулятора, `/api/v1/` в URL и доступность Go API |
| На Android не открывается аватар | `S3_PUBLIC_ENDPOINT` должен быть доступен устройству; после изменения перезапустите API |
| Не приходит письмо | SMTP-логин и пароль приложения, порт, TLS-режим, сетевые ограничения и папку «Спам» |
| `permission denied` при обращении к БД | Выполнен ли `make db-security`; совпадают ли роли и пароли с `.env` |
| После изменения пароля БД не подключается | Переменные `POSTGRES_*` инициализируют новый том; пароль существующей роли меняется отдельно |
| Чат не открывается | Состояние участия `confirmed` и запуск `tonight-chat`; логи: `docker compose logs --tail=100 tonight-chat` |

[К документации](README.md)
