package com.example.tonight.feature.feed.presentation.filters

import com.example.tonight.feature.auth.domain.model.Interest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ActivityFiltersTest {
    private val moscow = ZoneId.of("Europe/Moscow")

    @Test
    fun allDatesOmitsBoundsAndTrimsSearch() {
        val query = ActivityFilters(
            interest = Interest(42, 2, "Стратегии", isActive = true),
            sort = ActivitySort.Newest,
        ).toQuery(cityId = 1, searchText = "  настолки  ", zone = moscow)

        assertEquals(1L, query.cityId)
        assertEquals("настолки", query.search)
        assertEquals(42L, query.interestId)
        assertEquals("created_at", query.sort)
        assertNull(query.startsFrom)
        assertNull(query.startsTo)
    }

    @Test
    fun periodIncludesTheWholeLastDay() {
        val query = ActivityFilters(
            date = ActivityDate.Period(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 16)),
        ).toQuery(cityId = 1, searchText = " ", zone = moscow)

        assertNull(query.search)
        assertEquals("2026-12-14T00:00:00+03:00", query.startsFrom)
        assertEquals("2026-12-17T00:00:00+03:00", query.startsTo)
    }

    @Test
    fun todayUsesLocalMidnightOnBothSidesOfADaylightSavingChange() {
        val query = ActivityFilters(date = ActivityDate.Today).toQuery(
            cityId = 1,
            searchText = "",
            zone = ZoneId.of("Europe/Berlin"),
            today = LocalDate.of(2026, 3, 29),
        )

        assertEquals("2026-03-29T00:00:00+01:00", query.startsFrom)
        assertEquals("2026-03-30T00:00:00+02:00", query.startsTo)
    }

    @Test
    fun weekendIncludesCurrentSundayAndFindsTheNextWeekendOnMonday() {
        val filters = ActivityFilters(date = ActivityDate.Weekend)
        val sunday = filters.toQuery(1, "", moscow, LocalDate.of(2026, 12, 13))
        val monday = filters.toQuery(1, "", moscow, LocalDate.of(2026, 12, 14))

        assertEquals("2026-12-12T00:00:00+03:00", sunday.startsFrom)
        assertEquals("2026-12-14T00:00:00+03:00", sunday.startsTo)
        assertEquals("2026-12-19T00:00:00+03:00", monday.startsFrom)
        assertEquals("2026-12-21T00:00:00+03:00", monday.startsTo)
    }
}
