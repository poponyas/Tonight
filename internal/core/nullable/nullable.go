package core_nullable

import (
	"encoding/json/v2"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

type Nullable[T any] struct {
	Value *T
	Set   bool
}

func (n *Nullable[T]) UnmarshalJSON(b []byte) error {
	n.Set = true
	if err := json.Unmarshal(b, &n.Value, json.RejectUnknownMembers(true)); err != nil {
		return core_errors.ErrInvalidRequest
	}

	return nil
}
