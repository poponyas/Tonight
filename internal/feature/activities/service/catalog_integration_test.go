package activities_service_test

import (
	"testing"

	catalog_repository "github.com/poponyas/Tonight/internal/feature/catalog/repository"
)

func TestCatalogCitiesSearchAndPagination(t *testing.T) {
	pool, _ := newActivityEdgeEnvironment(t)
	repository := catalog_repository.NewCatalogRepository(pool)
	for _, name := range []string{"Москва", "Можайск", "Казань"} {
		if _, err := pool.Pool.Exec(t.Context(), `INSERT INTO cities (name, region_name, time_zone) VALUES ($1, 'Регион', 'Europe/Moscow')`, name); err != nil {
			t.Fatal(err)
		}
	}
	cities, err := repository.GetCities(t.Context(), "МО", 20, 0)
	if err != nil || len(cities) != 2 {
		t.Fatalf("поиск должен найти два города без учёта регистра: %+v, %v", cities, err)
	}
	if cities[0].Name != "Можайск" || cities[1].Name != "Москва" || cities[0].TimeZone != "Europe/Moscow" || cities[0].RegionName != "Регион" {
		t.Errorf("неверный порядок или поля городов: %+v", cities)
	}
	page, err := repository.GetCities(t.Context(), "мо", 1, 1)
	if err != nil || len(page) != 1 || page[0] != cities[1] {
		t.Errorf("неверная пагинация городов: %+v, %v", page, err)
	}
	empty, err := repository.GetCities(t.Context(), "Несуществующий город", 20, 0)
	if err != nil || len(empty) != 0 {
		t.Errorf("ожидался пустой поиск: %+v, %v", empty, err)
	}
}

func TestCatalogActiveCategoriesAndInterests(t *testing.T) {
	pool, _ := newActivityEdgeEnvironment(t)
	repository := catalog_repository.NewCatalogRepository(pool)
	var activeID, inactiveID int64
	if err := pool.Pool.QueryRow(t.Context(), `INSERT INTO categories (name, is_active) VALUES ('Спорт', true) RETURNING id`).Scan(&activeID); err != nil {
		t.Fatal(err)
	}
	if err := pool.Pool.QueryRow(t.Context(), `INSERT INTO categories (name, is_active) VALUES ('Архив', false) RETURNING id`).Scan(&inactiveID); err != nil {
		t.Fatal(err)
	}
	var interestID int64
	if err := pool.Pool.QueryRow(t.Context(), `INSERT INTO interests (category_id, name, is_active) VALUES ($1, 'Бег', true) RETURNING id`, activeID).Scan(&interestID); err != nil {
		t.Fatal(err)
	}
	if _, err := pool.Pool.Exec(t.Context(), `INSERT INTO interests (category_id, name, is_active) VALUES ($1, 'Скрытый интерес', false), ($2, 'Интерес архива', true)`, activeID, inactiveID); err != nil {
		t.Fatal(err)
	}
	categories, err := repository.GetCategories(t.Context())
	if err != nil || len(categories) != 1 || categories[0].ID != activeID || categories[0].Name != "Спорт" || !categories[0].IsActive {
		t.Fatalf("неактивная категория не должна попадать в каталог: %+v, %v", categories, err)
	}
	interests, err := repository.GetInterests(t.Context(), activeID)
	if err != nil || len(interests) != 1 || interests[0].ID != interestID || interests[0].CategoryID != activeID || interests[0].Name != "Бег" || !interests[0].IsActive {
		t.Errorf("неверный каталог интересов: %+v, %v", interests, err)
	}
	for _, categoryID := range []int64{inactiveID, -1} {
		items, err := repository.GetInterests(t.Context(), categoryID)
		if err != nil || len(items) != 0 {
			t.Errorf("для неактивной/отсутствующей категории ожидался пустой список: %+v, %v", items, err)
		}
	}
}
