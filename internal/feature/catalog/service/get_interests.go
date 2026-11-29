package catalog_service

import (
	"context"
	"fmt"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *CatalogService) GetInterests(
	ctx context.Context,
	categoryID int64,
) ([]domain.Interest, error) {
	if categoryID <= 0 {
		return nil, fmt.Errorf("category_id must be positive: %w", core_errors.ErrInvalidRequest)
	}

	interests, err := s.catalogRepo.GetInterests(ctx, categoryID)
	if err != nil {
		return nil, fmt.Errorf("get interests: %w", err)
	}

	return interests, nil
}
