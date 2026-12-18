# Исследование производительности PostgreSQL

Исследование оценивает влияние индексов на типичные операции приложения. Исходные SQL-сценарии, сохранённые планы выполнения и графики находятся в [performance/](../performance/).

## Методика

Для сохранённых замеров использовалась прежняя версия `database/seeds/seed_load.sql` (коммит `fa882b9`), которая формировала нагрузочный набор из 10 000 пользователей и 100 000 встреч, связанных с городами, категориями и регистрациями. Сценарии сравнивают планы до и после добавления индексов на одной базе внутри транзакции. В запросах используется `EXPLAIN (ANALYZE, BUFFERS)`, в исследовании вставок дополнительно учитывается WAL.

| Сценарий | SQL | Характеристика |
| --- | --- | --- |
| Встречи в городе | [01_city_activities.sql](../performance/01_city_activities.sql) | Выборка актуальных встреч, сортировка и ограничение выдачи |
| Участие пользователя | [02_user_registrations.sql](../performance/02_user_registrations.sql) | История активных регистраций пользователя |
| Участники встречи | [03_activity_participants.sql](../performance/03_activity_participants.sql) | Получение подтверждённых участников |
| Стоимость записи | [04_index_write_cost.sql](../performance/04_index_write_cost.sql) | Измерение времени вставок, буферов и WAL |

В первом сценарии сохранён один прогретый замер каждой конфигурации. Второй, третий и сценарий вставок используют несколько повторов. Экспериментальные индексы создаются в SQL-сценариях и откатываются вместе с транзакцией. Их наличие в эксперименте не равнозначно применению их в миграциях.

## Результаты чтения

| Запрос | До индекса, мс | После индекса, мс |
| --- | ---: | ---: |
| Встречи в городе | 3,648 | 0,012 |
| Участие пользователя | 5,352 | 0,021 |
| Участники встречи | 0,013 | 0,012 |

![Время выполнения запросов](../performance/graphs/graph_01_read_time.png)

Значения взяты из [первого](../performance/explain_01_city_activities.txt), [второго](../performance/explain_02_user_registrations.txt) и [третьего](../performance/explain_03_activity_participants.txt) сохранённых планов. Для запросов 2 и 3 приведены медианы пяти повторов. В третьем сценарии было только два подтверждённых участника, поэтому абсолютная разница мала.

## Дополнительные измерения

| Метрика | График |
| --- | --- |
| Буферы при чтении | [graph_02_buffers.png](../performance/graphs/graph_02_buffers.png) |
| Время вставок | [graph_03_insert_time.png](../performance/graphs/graph_03_insert_time.png) |
| Объём WAL при вставках | [graph_04_insert_wal.png](../performance/graphs/graph_04_insert_wal.png) |

Для анализа стоимости записи см. [сохранённый EXPLAIN](../performance/explain_04_index_write_cost.txt). Дополнительные индексы имеют стоимость обслуживания при вставке и обновлении, поэтому выгода оценивается по результатам чтения и записи вместе.

## Воспроизведение

Используйте выделенную локальную БД, подготовленную миграциями и справочниками. Нагрузочный seed вставляет большой объём данных, поэтому не запускайте его в рабочей БД с пользовательскими записями.

Для новых замеров используйте актуальный [генератор тестовых данных](../database/seeds/README.md). Его нагрузочный режим имеет другое распределение и объём данных. Для воспроизведения исходного набора сохранённых замеров можно получить прежнюю версию SQL из Git (коммит `fa882b9`).

```bash
git show fa882b9:database/seeds/seed_load.sql | docker compose exec -T tonight-postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1'
```

В локальном окружении из [getting-started.md](getting-started.md) после подготовки новой экспериментальной БД:

```bash
docker compose exec -T tonight-postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1 -f /seeds/seed_load.sql'
docker compose exec -T tonight-postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1' < performance/01_city_activities.sql
```

В Windows PowerShell SQL-файл можно передать через стандартный ввод:

```powershell
Get-Content -Raw performance/01_city_activities.sql | docker compose exec -T tonight-postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1'
```

Остальные SQL-сценарии выполняются аналогично, результаты сохраняются отдельно. Графики можно построить по сохранённым планам с помощью [perfomance_plots.py](../performance/graphs/perfomance_plots.py). Из корня репозитория запустите `python performance/graphs/perfomance_plots.py --logs performance --output performance/graphs` в окружении с NumPy и Matplotlib.

Результаты зависят от объёма и распределения данных, кэшей, аппаратной среды и конфигурации PostgreSQL. Исследование сравнивает конкретные запросы и наборы данных.

[К документации](README.md)
