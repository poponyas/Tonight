BEGIN;

SELECT pg_advisory_xact_lock(hashtextextended('tonight:auth-reference-seed', 0));


create temporary table temp_cities (
    region text,
    city text,
    timezone text
) on commit drop;

\copy temp_cities (region, city, timezone) from '/seeds/cities.csv' with (format csv, header true, encoding 'UTF8')

insert into cities (name, region_name, time_zone)
select distinct
    t.city,
    t.region,
    case t.timezone
        when 'UTC+2' then 'Europe/Kaliningrad'
        when 'UTC+3' then 'Europe/Moscow'
        when 'UTC+4' then 'Europe/Samara'
        when 'UTC+5' then 'Asia/Yekaterinburg'
        when 'UTC+6' then 'Asia/Omsk'
        when 'UTC+7' then 'Asia/Krasnoyarsk'
        when 'UTC+8' then 'Asia/Irkutsk'
        when 'UTC+9' then 'Asia/Yakutsk'
        when 'UTC+10' then 'Asia/Vladivostok'
        when 'UTC+11' then 'Asia/Magadan'
        when 'UTC+12' then 'Asia/Kamchatka'
    end
from temp_cities t
where not exists (
    select 1
    from cities c
    where c.name = t.city
      and c.region_name = t.region
);


insert into cities (name, region_name, time_zone)
select v.name, v.region_name, v.time_zone
from (
    values
        ('Москва', 'Москва', 'Europe/Moscow'),
        ('Санкт-Петербург', 'Санкт-Петербург', 'Europe/Moscow')
) as v(name, region_name, time_zone)
where not exists (
    select 1
    from cities c
    where c.name = v.name
      and c.region_name = v.region_name
);



insert into categories (name, is_active)
values
    ('Досуг', true),
    ('Спорт', true),
    ('Культура', true),
    ('Музыка', true),
    ('Киберспорт', true),
    ('Образование', true),
    ('Путешествия', true),
    ('Общение', true),
    ('Творчество', true),
    ('Гастрономия', true)
on conflict (name) do nothing;

insert into interests (category_id, name, is_active)
select c.id, v.interest_name, true
from (
    values
        ('Досуг', 'Настольные игры'),
        ('Досуг', 'Прогулки'),
        ('Досуг', 'Боулинг'),
        ('Досуг', 'Бильярд'),

        ('Спорт', 'Футбол'),
        ('Спорт', 'Баскетбол'),
        ('Спорт', 'Волейбол'),
        ('Спорт', 'Хоккей'),
        ('Спорт', 'Теннис'),
        ('Спорт', 'Бег'),
        ('Спорт', 'Фитнес'),

        ('Культура', 'Кино'),
        ('Культура', 'Театр'),
        ('Культура', 'Музеи'),
        ('Культура', 'Выставки'),

        ('Музыка', 'Концерты'),
        ('Музыка', 'Фестивали'),
        ('Музыка', 'Караоке'),

        ('Киберспорт', 'Dota 2'),
        ('Киберспорт', 'CS2'),
        ('Киберспорт', 'Valorant'),

        ('Образование', 'Программирование'),
        ('Образование', 'Лекции'),
        ('Образование', 'Иностранные языки'),

        ('Путешествия', 'Походы'),
        ('Путешествия', 'Экскурсии'),
        ('Путешествия', 'Туризм'),

        ('Общение', 'Знакомства'),
        ('Общение', 'Нетворкинг'),

        ('Творчество', 'Фотография'),
        ('Творчество', 'Рисование'),
        ('Творчество', 'Танцы'),

        ('Гастрономия', 'Кулинария'),
        ('Гастрономия', 'Дегустации')
) as v(category_name, interest_name)
join categories c on c.name = v.category_name
on conflict (category_id, name) do nothing;

COMMIT;


