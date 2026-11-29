package catalog_service

import (
	"context"
	"fmt"
	"strings"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *CatalogService) GetCities(
	ctx context.Context,
	search string,
	limit *int,
	offset *int,
) ([]domain.City, error) {
	search = strings.TrimSpace(search)

	actualLimit := 20
	if limit != nil {
		actualLimit = *limit
	}

	actualOffset := 0
	if offset != nil {
		actualOffset = *offset
	}

	if actualLimit < 1 || actualLimit > 100 {
		return nil, fmt.Errorf("limit must be between 1 and 100: %w", core_errors.ErrInvalidRequest)
	}
	if actualOffset < 0 {
		return nil, fmt.Errorf("offset must not be negative: %w", core_errors.ErrInvalidRequest)
	}

	cities, err := s.catalogRepo.GetCities(ctx, search, actualLimit, actualOffset)
	if err != nil {
		return nil, fmt.Errorf("get cities: %w", err)
	}

	return cities, nil
}
