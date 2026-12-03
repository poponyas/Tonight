package profile_service

import (
	"context"
	"fmt"
	"strings"
	"unicode/utf8"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_nullable "github.com/poponyas/Tonight/internal/core/nullable"
	profile_repository "github.com/poponyas/Tonight/internal/feature/profile/repository"
)

type PatchProfileInput struct {
	DisplayName core_nullable.Nullable[string]
	CityID      core_nullable.Nullable[int64]
	Bio         core_nullable.Nullable[string]
}

func (s *ProfileService) PatchProfile(
	ctx context.Context,
	userID uuid.UUID,
	patch PatchProfileInput,
) (ProfileResult, error) {
	if userID == uuid.Nil {
		return ProfileResult{}, fmt.Errorf("user ID must not be nil: %w", core_errors.ErrUnauthorized)
	}
	if !patch.DisplayName.Set && !patch.CityID.Set && !patch.Bio.Set {
		return ProfileResult{}, fmt.Errorf("profile patch must contain at least one field: %w", core_errors.ErrInvalidRequest)
	}

	params := profile_repository.PatchProfileParams{UserID: userID}

	if patch.DisplayName.Set {
		if patch.DisplayName.Value == nil {
			return ProfileResult{}, fmt.Errorf("display_name must not be null: %w", core_errors.ErrInvalidName)
		}
		name := strings.TrimSpace(*patch.DisplayName.Value)
		length := utf8.RuneCountInString(name)
		if length < 1 || length > 80 {
			return ProfileResult{}, fmt.Errorf("invalid display_name: %w", core_errors.ErrInvalidName)
		}
		params.DisplayName = &name
	}

	if patch.CityID.Set {
		if patch.CityID.Value == nil || *patch.CityID.Value <= 0 {
			return ProfileResult{}, fmt.Errorf("city_id must be a positive integer: %w", core_errors.ErrInvalidCity)
		}
		ok, err := s.profileRepository.GetCity(ctx, *patch.CityID.Value)
		if err != nil {
			return ProfileResult{}, fmt.Errorf("get city: %w", err)
		}

		if !ok {
			return ProfileResult{}, fmt.Errorf("invalid city: %w", core_errors.ErrInvalidCity)
		}

		params.CityID = patch.CityID.Value
	}

	if patch.Bio.Set && patch.Bio.Value != nil && utf8.RuneCountInString(*patch.Bio.Value) > 500 {
		return ProfileResult{}, fmt.Errorf("bio exceeds 500 characters: %w", core_errors.ErrInvalidBio)
	}

	params.BioSet = patch.Bio.Set
	params.Bio = patch.Bio.Value

	profile, city, err := s.profileRepository.PatchProfile(ctx, params)
	if err != nil {
		return ProfileResult{}, fmt.Errorf("patch profile: %w", err)
	}

	return s.buildProfileResult(ctx, profile, city)
}
