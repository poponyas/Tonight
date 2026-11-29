package core_frompath

import (
	"fmt"
	"net/http"
	"strconv"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func GetQueriesInt(r *http.Request, name string) (*int, error) {
	query := r.URL.Query()
	if !query.Has(name) {
		return nil, nil
	}

	value, err := strconv.Atoi(query.Get(name))
	if err != nil {
		return nil, fmt.Errorf(
			"query parameter %q must be an integer: %w",
			name,
			core_errors.ErrInvalidRequest,
		)
	}

	return &value, nil
}

func GetQueriesInt64(r *http.Request, name string) (*int64, error) {
	query := r.URL.Query()
	if !query.Has(name) {
		return nil, nil
	}

	value, err := strconv.ParseInt(query.Get(name), 10, 64)
	if err != nil {
		return nil, fmt.Errorf(
			"query parameter %q must be a 64-bit integer: %w",
			name,
			core_errors.ErrInvalidRequest,
		)
	}

	return &value, nil
}

func GetQueriesString(r *http.Request, name string) (*string, error) {
	query := r.URL.Query()
	if !query.Has(name) {
		return nil, nil
	}

	value := query.Get(name)
	return &value, nil
}
