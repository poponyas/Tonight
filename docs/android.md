# Android-клиент

Клиент реализован на Kotlin и Jetpack Compose. Минимальная версия Android — 8.0 (API 26). Конфигурация сборки находится в [android/app/build.gradle.kts](../android/app/build.gradle.kts), версии библиотек — в [libs.versions.toml](../android/gradle/libs.versions.toml).

## Архитектура

Используется feature-first организация с разделением ответственности по слоям Clean Architecture, MVVM и однонаправленным потоком данных (UDF).

```mermaid
flowchart TD
    Screen[Compose экран] -->|События| VM[ViewModel]
    VM -->|UiState| Screen
    VM --> UC[UseCase / доменная логика]
    UC --> Contract[Контракт репозитория]
    Impl[Реализация репозитория] -.-> Contract
    Impl --> Remote[Retrofit / OkHttp]
    Impl --> Local[DataStore]
```

- `presentation` — Compose-экраны, ViewModel, события и состояния интерфейса.
- `domain` — модели, типизированные результаты, контракты репозиториев и UseCase.
- `data` — DTO, преобразования данных, сетевые и локальные источники, реализации репозиториев.
- `di` — связывание зависимостей через Dagger Hilt.

Часть небольших функций имеет более компактную организацию файлов в пределах соответствующих слоёв.

## Функциональные модули

| Пакет | Назначение |
| --- | --- |
| `auth` | Онбординг, регистрация, восстановление пароля, управление сессией |
| `feed` | Лента, категории, фильтры, карточки, создание и редактирование встреч, участие |
| `profile` | Свой и чужой профиль, редактирование, интересы и аватар |
| `chat` | История и обмен сообщениями в реальном времени |
| `statistics` | Пользовательская и административная статистика |

Все пакеты находятся в [feature/](../android/app/src/main/java/com/example/tonight/feature/). Общая навигация размещена в [navigation/](../android/app/src/main/java/com/example/tonight/navigation/), тема и общие UI-компоненты — в [ui/](../android/app/src/main/java/com/example/tonight/ui/).

## Состояние, навигация и интерфейс

- ViewModel хранит состояние на основе `StateFlow`, а Compose подписывается с учётом жизненного цикла через `collectAsStateWithLifecycle`.
- `SavedStateHandle` используется для навигационных аргументов и сохранения отдельных состояний.
- Типизированные маршруты Navigation Compose описывают графы и переходы между экранами.
- Пользовательские строки хранятся в [Android-ресурсах](../android/app/src/main/res/values/strings.xml).
- Тема использует Material 3, фирменную палитру и шрифт Manrope.

## Сеть и сессия

[NetworkModule](../android/app/src/main/java/com/example/tonight/di/NetworkModule.kt) настраивает Retrofit, OkHttp и `kotlinx.serialization`. WebSocket чата также использует OkHttp.

[SessionManager](../android/app/src/main/java/com/example/tonight/feature/auth/domain/session/SessionManager.kt) управляет активной сессией, обновляет access-токен при истечении срока и координирует обновление токенов через `Mutex`. Сессия сохраняется в DataStore с шифрованием Google Tink и ключом AES-256-GCM из Android Keystore.

При отладке адрес API передаётся параметром Gradle `tonight.debugApiBaseUrl`. Для распространения приложения требуется конфигурация релизного адреса API и проверка подписанной сборки с действующим HTTPS-сервером.

## Проверки

Unit-тесты расположены в [app/src/test/](../android/app/src/test/). Команды сборки, тестирования и установки приведены в [руководстве по локальному запуску](getting-started.md) и разделе [тестирования](testing.md).

[К документации](README.md)
