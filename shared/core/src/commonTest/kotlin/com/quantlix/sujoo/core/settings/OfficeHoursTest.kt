package com.quantlix.sujoo.core.settings

import com.quantlix.sujoo.core.Settings
import com.quantlix.sujoo.core.cities.CITIES
import com.quantlix.sujoo.core.cities.CustomPlace
import com.quantlix.sujoo.core.cities.DAY_MS
import com.quantlix.sujoo.core.cities.MINUTE_MS
import com.quantlix.sujoo.core.cities.epochDay
import com.quantlix.sujoo.core.cities.nearestCities
import com.quantlix.sujoo.core.cities.searchCities
import com.quantlix.sujoo.core.cities.zoneById
import com.quantlix.sujoo.core.events.State
import com.quantlix.sujoo.core.view
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Office hours, typed-in places, and the offline search, on Lahore on 26 November 2026. */
class OfficeHoursTest {
    /** A wall-clock time in Lahore (UTC+5). */
    private fun lahore(
        hour: Int,
        minute: Int = 0,
    ) = epochDay(2026, 11, 26) * DAY_MS + (hour * 60 + minute - 300) * MINUTE_MS

    private fun settings(hours: OfficeHours?) = Settings("pk-lahore", "karachi", asrHanafi = true, offsetMin = 0, officeHours = hours)

    @Test
    fun aBlockCoversItsDaysAndCrossesMidnight() {
        val workday = WorkHours(setOf(1, 2, 3, 4, 5), 9 * 60, 18 * 60)
        assertEquals(true, workday.covers(4, 13 * 60)) // Thursday lunchtime
        assertEquals(false, workday.covers(6, 13 * 60)) // Saturday
        assertEquals(false, workday.covers(4, 18 * 60)) // the end is exclusive
        assertEquals(true, workday.covers(4, 17 * 60 + 59))

        val night = WorkHours(setOf(4), 22 * 60, 6 * 60)
        assertEquals(true, night.covers(4, 23 * 60)) // Thursday night
        assertEquals(true, night.covers(5, 2 * 60)) // the small hours of Friday, same block
        assertEquals(false, night.covers(5, 8 * 60))
    }

    @Test
    fun theStoredLineRoundTripsAndRejectsWrongInput() {
        val hours = OfficeHours(listOf(WorkHours(setOf(1, 2, 3, 4, 5), 9 * 60, 18 * 60), WorkHours(setOf(6), 10 * 60, 13 * 60)))
        assertEquals(hours.summary(), OfficeHours.decode(hours.encode())?.summary())
        assertEquals("Mon–Fri · 09:00–18:00", WorkHours(setOf(1, 2, 3, 4, 5), 540, 1080).label)
        assertEquals("Every day · 00:00–24:00", WorkHours(setOf(0, 1, 2, 3, 4, 5, 6), 0, 1440).label)

        assertNull(OfficeHours.decode(null))
        assertNull(OfficeHours.decode(""))
        assertNull(OfficeHours.decode("mon,tue|09:00"))
        assertNull(OfficeHours.decode("|09:00|18:00"))
        assertTrue(OfficeHours.validate(emptySet(), 540, 1080).isFailure)
        assertTrue(OfficeHours.validate(setOf(1), 540, 540).isFailure) // start == end is no block at all
        assertTrue(OfficeHours.validate(setOf(1), 540, 1440).isSuccess) // end of day is allowed
        assertEquals(1440, OfficeHours.minutesOf("24:00"))
        assertNull(OfficeHours.minutesOf("24:30"))
        assertNull(OfficeHours.minutesOf("9"))
    }

    /** A Dhuhr whose reminder falls outside office hours is never due, and no intent is planned for it. */
    @Test
    fun aReminderOutsideOfficeHoursIsNotDue() {
        val open = settings(null)
        assertEquals(State.DUE, assertNotNull(view(open, emptyList(), lahore(13, 30))).current?.state)

        // 09:00–11:00 leaves Dhuhr's reminder (just before noon) and Asr's out of hours: the window stays Open, with no reminder.
        val mornings = settings(OfficeHours(listOf(WorkHours(setOf(4), 9 * 60, 11 * 60))))
        val view = assertNotNull(view(mornings, emptyList(), lahore(13, 30)))
        assertEquals(State.OPEN, view.current?.state)
        assertNull(view.reminder(emptySet()))
        assertEquals(true, view.current?.outsideOfficeHours)
        assertTrue(view.intents.none { it.instanceId == view.current?.instance?.id })

        // The summary is what the Today screen reads.
        assertEquals("Thu · 09:00–11:00", view.officeHours?.summary())
    }

    /** An empty office-hours list means "any time", never "never". */
    @Test
    fun emptyOfficeHoursMeanAnyTime() {
        val view = assertNotNull(view(settings(OfficeHours(emptyList())), emptyList(), lahore(13, 30)))
        assertNull(view.officeHours)
        assertEquals(State.DUE, view.current?.state)
    }

    @Test
    fun aTypedInPlaceComputesLikeACity() {
        val place = assertNotNull(CustomPlace.validate("My office", 31.5204, 74.3587, "Asia/Karachi").getOrNull())
        val typed = Settings(place.id, "karachi", asrHanafi = true, offsetMin = 0, customPlace = place)
        val city = Settings("pk-lahore", "karachi", asrHanafi = true, offsetMin = 0)
        val typedView = assertNotNull(view(typed, emptyList(), lahore(13, 30)))
        val cityView = assertNotNull(view(city, emptyList(), lahore(13, 30)))
        assertEquals("My office", typedView.city.name)
        // Same coordinates as Lahore, so the same wall-clock times.
        assertEquals(cityView.today.map { it.startClock }, typedView.today.map { it.startClock })
        // The id is part of every instance id, so events and instances stay keyed to this place alone.
        assertTrue(typedView.today.all { it.instance.id.startsWith(place.id) })
    }

    @Test
    fun aTypedInPlaceIsValidatedAndItsIdIgnoresTheName() {
        val a = assertNotNull(CustomPlace.validate("Home", 24.8607, 67.0011, "Asia/Karachi").getOrNull())
        val b = assertNotNull(CustomPlace.validate("Karachi", 24.8607, 67.0011, "Asia/Karachi").getOrNull())
        assertEquals(a.id, b.id)
        assertTrue('/' !in a.id)
        assertEquals(a.id, CustomPlace.decode(a.encode())?.id)
        assertEquals("Asia/Karachi", CustomPlace.zoneOfId(a.id)?.id)

        assertTrue(CustomPlace.validate("", 24.8, 67.0, "Asia/Karachi").isFailure)
        assertTrue(CustomPlace.validate("Home", 91.0, 67.0, "Asia/Karachi").isFailure)
        assertTrue(CustomPlace.validate("Home", 24.8, 181.0, "Asia/Karachi").isFailure)
        assertTrue(CustomPlace.validate("Home", 24.8, 67.0, "Mars/Olympus").isFailure)
        assertTrue(CustomPlace.validate("Home|away", 24.8, 67.0, "Asia/Karachi").isFailure)
        assertNull(CustomPlace.decode("broken"))
    }

    @Test
    fun aCustomPlaceWithAnUnknownZoneGivesNoView() {
        val place = assertNotNull(CustomPlace.validate("Home", 24.8607, 67.0011, "Asia/Karachi").getOrNull())
        val settings = Settings(place.id, "karachi", true, 0, customPlace = place)
        assertEquals(true, view(settings, emptyList(), lahore(13, 30)) != null)
        // The stored id must match the place, or the settings are a trust boundary that failed.
        val mismatched = Settings("custom:Asia/Karachi:1:2", "karachi", true, 0, customPlace = place)
        assertNull(view(mismatched, emptyList(), lahore(13, 30)))
    }

    @Test
    fun searchFindsPlacesByNameCountryAndPrefix() {
        assertTrue(CITIES.size >= 150, "the list must be much larger than the first slice")
        assertEquals("pk-lahore", searchCities("lahore").first().id)
        assertEquals("pk-karachi", searchCities("KARACHI").first().id)
        assertTrue(searchCities("pakistan").all { it.country == "PK" })
        assertTrue(searchCities("lahore").first().name.startsWith("Lahore"))
        assertEquals(CITIES.size.coerceAtMost(40), searchCities("").size)
        assertTrue(searchCities("zzzzz").isEmpty())
        // A small town, not just a capital, is in the list.
        assertTrue(searchCities("sheikhupura").any { it.id == "pk-sheikhupura" })
    }

    @Test
    fun nearestCitiesIsOrderedAndSuggestsAZone() {
        val nearest = nearestCities(31.55, 74.35, limit = 3)
        assertEquals("pk-lahore", nearest.first().first.id)
        assertTrue(nearest.first().second < 10.0)
        assertTrue(nearest.zipWithNext().all { (a, b) -> a.second <= b.second })
        assertNotNull(
            zoneById(
                nearest
                    .first()
                    .first.zone.id,
            ),
        )
        // A city switch keeps the method and drops a typed-in place.
        val typed = Settings("custom:Asia/Karachi:1:2", "karachi", true, 0)
        assertEquals("gb-london", typed.withCity("gb-london").cityId)
        assertNull(typed.withCity("gb-london").customPlace)
    }
}
