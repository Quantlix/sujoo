package com.quantlix.sujoo.core.cities

import com.quantlix.sujoo.core.city
import com.quantlix.sujoo.core.utc
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ZonesTest {
    @Test
    fun civilDatesRoundTrip() {
        assertEquals(0, epochDay(1970, 1, 1))
        assertEquals("2026-11-26", isoDate(epochDay(2026, 11, 26)))
        assertEquals("2028-02-29", isoDate(epochDay(2028, 2, 29)))
        assertEquals(4, weekday(epochDay(2026, 11, 26))) // a Thursday
        for (day in epochDay(2024, 1, 1)..epochDay(2032, 1, 1)) {
            val (year, month, dayOfMonth) = civil(day)
            assertEquals(day, epochDay(year, month, dayOfMonth))
        }
    }

    @Test
    fun daylightSavingSwitchesOnTheRuleInstant() {
        val london = city("gb-london").zone
        assertEquals(0, london.offsetMinAt(utc(2026, 3, 29, 0, 59)))
        assertEquals(60, london.offsetMinAt(utc(2026, 3, 29, 1, 0)))
        assertEquals(60, london.offsetMinAt(utc(2026, 10, 25, 0, 59)))
        assertEquals(0, london.offsetMinAt(utc(2026, 10, 25, 1, 0)))

        val newYork = city("us-new-york").zone
        assertEquals(-300, newYork.offsetMinAt(utc(2027, 3, 14, 6, 59)))
        assertEquals(-240, newYork.offsetMinAt(utc(2027, 3, 14, 7, 0)))

        // Cairo switches at local midnight, so 00:00 never shows on the first day of summer time.
        val cairo = city("eg-cairo").zone
        assertEquals("23:59", cairo.clock(utc(2026, 4, 23, 21, 59)))
        assertEquals("01:00", cairo.clock(utc(2026, 4, 23, 22, 0)))
        assertEquals(epochDay(2026, 4, 24), cairo.localDay(utc(2026, 4, 23, 22, 0)))

        // Southern summer time spans the new year.
        val sydney = city("au-sydney").zone
        assertEquals(660, sydney.offsetMinAt(utc(2027, 1, 1)))
        assertEquals(600, sydney.offsetMinAt(utc(2027, 7, 1)))
    }

    @Test
    fun theCityZoneDecidesTheCivilDate() {
        val lahore = city("pk-lahore").zone
        val instant = utc(2026, 11, 26, 19, 30) // 00:30 on the 27th in Lahore
        assertEquals("2026-11-27", isoDate(lahore.localDay(instant)))
        assertEquals("00:30", lahore.clock(instant))
        assertEquals("01:15", city("af-kabul").zone.clock(utc(2026, 11, 26, 20, 45)))
    }

    @Test
    fun cityTableIsConsistent() {
        assertEquals(CITIES.size, CITIES.map { it.id }.toSet().size)
        for (city in CITIES) {
            assertTrue(city.lat in -90.0..90.0 && city.lon in -180.0..180.0, city.id)
            assertTrue(city.country in COUNTRIES, city.id)
            assertTrue(city.id.startsWith(city.country.lowercase() + "-"), city.id)
        }
    }
}
