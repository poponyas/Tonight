package com.example.tonight.feature.feed.presentation.activity_form

import com.example.tonight.feature.catalog.domain.model.Category
import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.feed.domain.model.ActivityPatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.OffsetDateTime
import java.time.ZoneOffset

class ActivityFormDraftTest {

    private val start = OffsetDateTime.parse("2030-01-02T18:00:00+03:00")
    private val now = start.minusHours(1).toInstant()
    private val draft = ActivityFormDraft(
        title = "  Board games  ",
        category = Category(id = 3, name = "Games", isActive = true),
        city = City(id = 14, name = "Arkhangelsk", regionName = ""),
        locationText = "Park",
        startsAt = start,
        capacity = "1",
        description = " ",
    )

    @Test
    fun checksRequiredFieldsAndTrimsWhitespace() {
        assertEquals(
            setOf(
                ActivityFormField.Title, ActivityFormField.Category, ActivityFormField.City,
                ActivityFormField.Location, ActivityFormField.StartsAt, ActivityFormField.Capacity,
            ),
            ActivityFormDraft(title = " ", locationText = " ").validationErrors(now),
        )
    }

    @Test
    fun acceptsOnePlaceAndLeavesOptionalFieldsUnset() {
        assertEquals(emptySet<ActivityFormField>(), draft.validationErrors(now))
        val request = draft.toNewActivity()
        assertEquals("Board games", request.title)
        assertEquals(1, request.capacity)
        assertEquals(14L, request.cityId)
        assertEquals(emptyList<Long>(), request.interestIds)
        assertNull(request.description)
        assertNull(request.endsAt)
    }

    @Test
    fun matchesServerLimitsIncludingUnicodeAndInt32() {
        val valid = draft.copy(title = "👋".repeat(150), capacity = "100")
        assertEquals(emptySet<ActivityFormField>(), valid.validationErrors(now))
        assertEquals(
            setOf(ActivityFormField.Title, ActivityFormField.Location, ActivityFormField.Capacity, ActivityFormField.Description),
            valid.copy(
                title = "👋".repeat(151),
                locationText = "A".repeat(301),
                capacity = "101",
                description = "A".repeat(2001),
            ).validationErrors(now),
        )
        assertEquals(setOf(ActivityFormField.Capacity), draft.copy(capacity = "0").validationErrors(now))
    }

    @Test
    fun comparesTimeBoundariesByInstant() {
        assertEquals(setOf(ActivityFormField.StartsAt), draft.validationErrors(start.toInstant()))
        assertEquals(
            setOf(ActivityFormField.EndsAt),
            draft.copy(endsAt = start.withOffsetSameInstant(ZoneOffset.UTC)).validationErrors(now),
        )
        assertEquals(emptySet<ActivityFormField>(), draft.copy(endsAt = start.plusMinutes(1)).validationErrors(now))
    }

    @Test
    fun editingTheStartPreservesTheExistingEnd() {
        val original = draft.copy(endsAt = start.plusHours(2))
        val movedStart = start.plusMinutes(30)
        val edited = original.copy(startsAt = movedStart)
        assertEquals(ActivityPatch(startsAt = movedStart), edited.changesFrom(original))
        assertEquals(
            setOf(ActivityFormField.EndsAt),
            original.copy(startsAt = start.plusHours(3)).validationErrors(now),
        )
        assertEquals(
            ActivityPatch(endsAt = ActivityPatch.NullableChange(null)),
            original.copy(endsAt = null).changesFrom(original),
        )
    }

    @Test
    fun omitsEquivalentValuesAndClearsOnlyAnExistingDescription() {
        val original = draft.copy(description = "Meet in the park", interestIds = setOf(1L, 2L))
        val edited = original.copy(
            title = original.title.trim(),
            capacity = "01",
            startsAt = start.withOffsetSameInstant(ZoneOffset.UTC),
            interestIds = setOf(2L, 1L),
        )
        assertEquals(ActivityPatch(), edited.changesFrom(original))
        assertEquals(
            ActivityPatch(description = ActivityPatch.NullableChange(null)),
            edited.copy(description = "  ").changesFrom(original),
        )
    }
}
