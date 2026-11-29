package catalog_transport

import (
	"context"

	"github.com/poponyas/Tonight/internal/core/domain"
)

type HTTPTransportCatalog struct {
	catalogService CatalogService
}

type CatalogService interface {
	GetCities(
		ctx context.Context,
		search string,
		limit *int,
		offset *int,
	) ([]domain.City, error)

	GetCategories(
		ctx context.Context,
	) ([]domain.Category, error)

	GetInterests(
		ctx context.Context,
		categoryID int64,
	) ([]domain.Interest, error)
}

func NewHTTPTransportCatalog(
	catalogService CatalogService,
) *HTTPTransportCatalog {
	return &HTTPTransportCatalog{
		catalogService: catalogService,
	}
}
