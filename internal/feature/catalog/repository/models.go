package catalog_repository

import (
	"github.com/poponyas/Tonight/internal/core/domain"
)

type CityModel struct {
	ID         int64  `db:"id"`
	Name       string `db:"name"`
	RegionName string `db:"region_name"`
	TimeZone   string `db:"time_zone"`
}

type CategoryModel struct {
	ID       int64  `db:"id"`
	Name     string `db:"name"`
	IsActive bool   `db:"is_active"`
}

func cityModelToCityDomain(cityModel CityModel) domain.City {
	return domain.City{
		ID:         cityModel.ID,
		Name:       cityModel.Name,
		RegionName: cityModel.RegionName,
		TimeZone:   cityModel.TimeZone,
	}
}

func cityModelsToDomains(cityModels []CityModel) []domain.City {
	cityDomain := make([]domain.City, len(cityModels))
	for i, city := range cityModels {
		cityDomain[i] = cityModelToCityDomain(city)
	}

	return cityDomain
}

func categoryModelToDomain(categoryModel CategoryModel) domain.Category {
	return domain.Category{
		ID:       categoryModel.ID,
		Name:     categoryModel.Name,
		IsActive: categoryModel.IsActive,
	}
}

func categoryModelsToDomains(categoryModels []CategoryModel) []domain.Category {
	categoryDomains := make([]domain.Category, len(categoryModels))
	for i, model := range categoryModels {
		categoryDomains[i] = categoryModelToDomain(model)
	}

	return categoryDomains
}

type InterestModel struct {
	ID         int64  `db:"id"`
	CategoryID int64  `db:"category_id"`
	Name       string `db:"name"`
	IsActive   bool   `db:"is_active"`
}

func interestModelToDomain(interestModel InterestModel) domain.Interest {
	return domain.Interest{
		ID:         interestModel.ID,
		CategoryID: interestModel.CategoryID,
		Name:       interestModel.Name,
		IsActive:   interestModel.IsActive,
	}
}

func interestModelsToDomains(interestModels []InterestModel) []domain.Interest {
	interests := make([]domain.Interest, len(interestModels))
	for i, model := range interestModels {
		interests[i] = interestModelToDomain(model)
	}
	return interests
}
