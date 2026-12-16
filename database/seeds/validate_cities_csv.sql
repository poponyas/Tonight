\set ON_ERROR_STOP on

BEGIN;

CREATE TEMP TABLE staged_cities (
    line_no integer GENERATED ALWAYS AS IDENTITY (START WITH 2),
    region text,
    city text,
    timezone text
) ON COMMIT DROP;

\copy staged_cities (region, city, timezone) FROM '/seeds/cities_validation_test.csv' WITH (FORMAT csv, HEADER true, ENCODING 'UTF8')

CREATE TEMP TABLE checked_cities ON COMMIT DROP AS
WITH normalized AS (
    SELECT line_no,
           NULLIF(btrim(region), '') AS region,
           NULLIF(btrim(city), '') AS city,
           NULLIF(btrim(timezone), '') AS timezone
    FROM staged_cities
),
mapped AS (
    SELECT n.*, z.time_zone
    FROM normalized AS n
    LEFT JOIN (
        VALUES
            ('UTC+2',  'Europe/Kaliningrad'),
            ('UTC+3',  'Europe/Moscow'),
            ('UTC+4',  'Europe/Samara'),
            ('UTC+5',  'Asia/Yekaterinburg'),
            ('UTC+6',  'Asia/Omsk'),
            ('UTC+7',  'Asia/Novosibirsk'),
            ('UTC+8',  'Asia/Irkutsk'),
            ('UTC+9',  'Asia/Yakutsk'),
            ('UTC+10', 'Asia/Vladivostok'),
            ('UTC+11', 'Asia/Magadan'),
            ('UTC+12', 'Asia/Kamchatka')
    ) AS z(csv_offset, time_zone) ON z.csv_offset = n.timezone
),
validated AS (
    SELECT m.*,
           CASE
               WHEN region IS NULL THEN 'Пустое название региона'
               WHEN city IS NULL THEN 'Пустое название города'
               WHEN char_length(region) > 120 THEN 'Название региона длиннее 120 символов'
               WHEN char_length(city) > 120 THEN 'Название города длиннее 120 символов'
               WHEN timezone IS NULL THEN 'Пустой часовой пояс'
               WHEN time_zone IS NULL THEN 'Неизвестный часовой пояс'
           END AS field_error
    FROM mapped AS m
)
SELECT v.*,
       CASE
           WHEN v.field_error IS NOT NULL THEN v.field_error
           WHEN EXISTS (
               SELECT 1
               FROM cities AS c
               WHERE c.name = v.city AND c.region_name = v.region
           ) THEN 'Город уже есть в базе'
           WHEN EXISTS (
               SELECT 1
               FROM validated AS previous
               WHERE previous.line_no < v.line_no
                 AND previous.city = v.city
                 AND previous.region = v.region
                 AND previous.field_error IS NULL
           ) THEN 'Дубликат в CSV'
       END AS error_reason
FROM validated AS v;

INSERT INTO cities (name, region_name, time_zone)
SELECT city, region, time_zone
FROM checked_cities
WHERE error_reason IS NULL
RETURNING id, name, region_name, time_zone;

SELECT line_no, region, city, timezone, error_reason
FROM checked_cities
WHERE error_reason IS NOT NULL
ORDER BY line_no;

ROLLBACK;