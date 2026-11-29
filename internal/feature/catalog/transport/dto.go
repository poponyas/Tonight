package catalog_transport

import "github.com/poponyas/Tonight/internal/core/domain"

type CityResponse struct {
	ID         int64  `json:"id"`
	Name       string `json:"name"`
	RegionName string `json:"region_name"`
	TimeZone   string `json:"time_zone"`
}

func cityDomainsToResponses(cities []domain.City) []CityResponse {
	responses := make([]CityResponse, len(cities))
	for i, city := range cities {
		responses[i] = CityResponse{
			ID:         city.ID,
			Name:       city.Name,
			RegionName: city.RegionName,
			TimeZone:   city.TimeZone,
		}
	}
	return responses
}

type CategoryResponse struct {
	ID       int64  `json:"id"`
	Name     string `json:"name"`
	IsActive bool   `json:"is_active"`
}

func categoryDomainsToResponses(categories []domain.Category) []CategoryResponse {
	responses := make([]CategoryResponse, len(categories))
	for i, category := range categories {
		responses[i] = CategoryResponse{
			ID:       category.ID,
			Name:     category.Name,
			IsActive: category.IsActive,
		}
	}
	return responses
}

type InterestResponse struct {
	ID         int64  `json:"id"`
	CategoryID int64  `json:"category_id"`
	Name       string `json:"name"`
	IsActive   bool   `json:"is_active"`
}

func interestDomainsToResponses(interests []domain.Interest) []InterestResponse {
	responses := make([]InterestResponse, len(interests))
	for i, interest := range interests {
		responses[i] = InterestResponse{
			ID:         interest.ID,
			CategoryID: interest.CategoryID,
			Name:       interest.Name,
			IsActive:   interest.IsActive,
		}
	}
	return responses
}
