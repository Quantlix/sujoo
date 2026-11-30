package com.quantlix.sujoo.core.times

import com.quantlix.sujoo.core.assertClock
import com.quantlix.sujoo.core.cities.COUNTRIES
import com.quantlix.sujoo.core.cities.MINUTE_MS
import com.quantlix.sujoo.core.cities.epochDay
import com.quantlix.sujoo.core.city
import com.quantlix.sujoo.core.method
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The project's own computed fixtures for 2026-11-26. */
class TimesTest {
    private val day = epochDay(2026, 11, 26)

    @Test
    fun karachiMatchesTheOwnComputedFixture() {
        val karachi = city("pk-karachi")
        val hanafi = dayTimes(karachi.lat, karachi.lon, day, method("karachi"), asrHanafi = true)
        assertClock("05:36", karachi, hanafi.fajr)
        assertClock("16:06", karachi, hanafi.asr)
        assertClock("17:42", karachi, hanafi.maghrib)
        assertClock("19:02", karachi, hanafi.isha)
        assertClock("15:22", karachi, dayTimes(karachi.lat, karachi.lon, day, method("karachi"), asrHanafi = false).asr)
    }

    @Test
    fun istanbulMatchesTheOwnComputedFixture() {
        val istanbul = city("tr-istanbul")
        val standard = dayTimes(istanbul.lat, istanbul.lon, day, method("mwl"), asrHanafi = false)
        assertClock("06:27", istanbul, standard.fajr)
        assertClock("15:19", istanbul, standard.asr)
        assertClock("19:10", istanbul, standard.isha)
        assertClock("15:58", istanbul, dayTimes(istanbul.lat, istanbul.lon, day, method("mwl"), asrHanafi = true).asr)
        // Diyanet publishes Asr with its 4-minute temkin.
        assertClock("15:23", istanbul, dayTimes(istanbul.lat, istanbul.lon, day, method("diyanet"), asrHanafi = false).asr)
    }

    @Test
    fun anUnreachableAngleIsNeverBounded() {
        val london = city("gb-london")
        val midsummer = dayTimes(london.lat, london.lon, epochDay(2026, 6, 21), method("mwl"), asrHanafi = false)
        assertNull(midsummer.fajr)
        assertNull(midsummer.isha)
        assertNotNull(midsummer.sunrise)
    }

    @Test
    fun ishaCanBeAnIntervalAfterMaghrib() {
        val dubai = city("ae-dubai")
        val times = dayTimes(dubai.lat, dubai.lon, day, method("gulf"), asrHanafi = false)
        assertEquals(90 * MINUTE_MS, assertNotNull(times.isha) - assertNotNull(times.maghrib))
    }

    @Test
    fun methodTableIsConsistent() {
        assertEquals(METHODS.size, METHODS.map { it.id }.toSet().size)
        for (country in COUNTRIES.keys) suggestMethod(country)?.let { method(it.methodId) }
        assertEquals("karachi", suggestMethod("PK")?.methodId)
        assertEquals(true, suggestMethod("PK")?.asrHanafi)
        assertNull(suggestMethod("GB"))
    }
}
