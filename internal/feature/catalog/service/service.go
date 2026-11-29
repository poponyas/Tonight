package catalog_service

import (
	"context"

	"github.com/poponyas/Tonight/internal/core/domain"
)

type CatalogService struct {
	catalogRepo CatalogRepository
}

type CatalogRepository interface {
	GetCities(
		ctx context.Context,
		search string,
		limit int,
		offset int,
	) ([]domain.City, error)

	GetCategories(
		ctx context.Context,
	) ([]domain.Category, error)

	GetInterests(
		ctx context.Context,
		categoryID int64,
	) ([]domain.Interest, error)
}

func NewCatalogService(
	catalogRepo CatalogRepository,
) *CatalogService {
	return &CatalogService{
		catalogRepo: catalogRepo,
	}
}
