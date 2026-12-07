package core_frompath

import (
	"fmt"
	"net/http"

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
