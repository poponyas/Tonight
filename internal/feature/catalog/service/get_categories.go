package catalog_service

import (
	"context"
	"fmt"

	"github.com/poponyas/Tonight/internal/core/domain"
)

func (s *CatalogService) GetCategories(
	ctx context.Context,
) ([]domain.Category, error) {
	response, err := s.catalogRepo.GetCategories(ctx)
	if err != nil {
		return nil, fmt.Errorf("get categories service: %w", err)
	}
	return response, nil
}
