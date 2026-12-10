package core_frompath

import (
	"fmt"
	"net/http"
	"strconv"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func GetUUIDFromPath(r *http.Request, name string) (uuid.UUID, error) {
	pathValue := r.PathValue(name)
	ID, err := uuid.Parse(pathValue)
	if err != nil {
		return uuid.Nil, fmt.Errorf("can't parse id: %w", core_errors.ErrInvalidPathValue)
	}
	return ID, nil
}

func GetInt64FromPath(r *http.Request, name string) (int64, error) {
	id, err := strconv.ParseInt(r.PathValue(name), 10, 64)
	if err != nil || id <= 0 {
		return 0, fmt.Errorf("path ID must be a positive integer: %w", core_errors.ErrInvalidPathValue)
	}
	return id, nil
}
