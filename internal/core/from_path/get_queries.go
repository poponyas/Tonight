package core_frompath

import (
	"fmt"
	"net/http"
	"strconv"
	"time"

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

func GetQueriesInt32(r *http.Request, name string) (*int32, error) {
	query := r.URL.Query()
	if !query.Has(name) {
		return nil, nil
	}

	value, err := strconv.ParseInt(query.Get(name), 10, 32)
	if err != nil {
		return nil, fmt.Errorf(
			"query parameter %q must be a 32-bit integer: %w",
			name,
			core_errors.ErrInvalidRequest,
		)
	}

	value32 := int32(value)
	return &value32, nil
}

func GetQueriesString(r *http.Request, name string) (*string, error) {
	query := r.URL.Query()
	if !query.Has(name) {
		return nil, nil
	}

	value := query.Get(name)
	return &value, nil
}

func GetQueriesTime(r *http.Request, name string) (*time.Time, error) {
	query := r.URL.Query()
	if !query.Has(name) {
		return nil, nil
	}

	value, err := time.Parse(time.RFC3339, query.Get(name))
	if err != nil {
		return nil, fmt.Errorf("parse query parameter %q: %w", name, err)
	}

	return &value, nil
}

func GetQueriesDate(r *http.Request, name string) (*time.Time, error) {
	query := r.URL.Query()
	if !query.Has(name) {
		return nil, nil
	}
	value, err := time.Parse(time.DateOnly, query.Get(name))
	if err != nil {
		return nil, fmt.Errorf("parse date query parameter %q: %w", name, err)
	}
	return &value, nil
}
