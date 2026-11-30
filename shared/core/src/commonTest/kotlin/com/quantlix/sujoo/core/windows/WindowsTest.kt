package com.quantlix.sujoo.core.windows

import com.quantlix.sujoo.core.cities.CITIES
import com.quantlix.sujoo.core.cities.epochDay
import com.quantlix.sujoo.core.cities.isoDate
import com.quantlix.sujoo.core.city
import com.quantlix.sujoo.core.method
import com.quantlix.sujoo.core.times.METHODS
import com.quantlix.sujoo.core.times.dayTimes
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WindowsTest {
    private val year = epochDay(2026, 11, 1)..epochDay(2027, 10, 31)

    /**
     * Invariants I1–I4 of the prayer-day model across a year: every bundled city with one method each, and every method in a
     * low-latitude, a high-latitude and a southern city. Every ninth day is enough to cross both solstices and keeps the run short.
     */
    @Test
    fun invariantsHoldAcrossAYear() {
        val cases =
            CITIES.mapIndexed { index, city -> city to METHODS[index % METHODS.size] } +
                METHODS.flatMap { method -> listOf("pk-karachi", "gb-london", "au-sydney").map { city(it) to method } }
        for ((index, case) in cases.withIndex()) {
            val (city, method) = case
            val hanafi = index % 2 == 0
            for (day in year step 9) {
                val times = dayTimes(city.lat, city.lon, day, method, hanafi)
                val next = dayTimes(city.lat, city.lon, day + 1, method, hanafi)
                val (fajr, dhuhr, asr, maghrib, isha) = prayerDay(city, day, times, next)
                val where = "${city.id} ${method.id} ${isoDate(day)}"
                // I1 and I4: below 48° every window exists; above it one may be uncomputable, never guessed.
                for (instance in listOf(fajr, dhuhr, asr, maghrib, isha)) {
                    assertTrue(instance.computable || abs(city.lat) > 48, "$where ${instance.prayer} is uncomputable")
                }
                if (fajr.computable && dhuhr.computable) assertTrue(fajr.end <= dhuhr.start, "I2 $where fajr")
                if (dhuhr.computable) assertEquals(asr.start, dhuhr.end, "I2 $where dhuhr")
                if (asr.computable && maghrib.computable) assertTrue(asr.end <= maghrib.start, "I2 $where asr")
                if (maghrib.computable) assertEquals(isha.start, maghrib.end, "I2 $where maghrib")
                if (isha.computable) assertEquals(next.fajr, isha.end, "I3 $where isha")
            }
        }
    }

    @Test
    fun ishaBelongsToTheDayItsDhuhrIsOn() {
        val lahore = city("pk-lahore")
        val day = epochDay(2026, 11, 26)
        val karachi = method("karachi")
        val isha =
            prayerDay(
                lahore,
                day,
                dayTimes(lahore.lat, lahore.lon, day, karachi, true),
                dayTimes(lahore.lat, lahore.lon, day + 1, karachi, true),
            ).last()
        assertEquals("pk-lahore/2026-11-26/isha", isha.id)
        // The window runs past local midnight into the 27th, yet stays the 26th's Isha.
        assertEquals(day + 1, lahore.zone.localDay(isha.end))
    }

    @Test
    fun aMissingBoundaryMakesTheWindowUncomputable() {
        val london = city("gb-london")
        val day = epochDay(2026, 6, 21)
        val mwl = method("mwl")
        val (fajr, dhuhr, _, maghrib, isha) =
            prayerDay(london, day, dayTimes(london.lat, london.lon, day, mwl, false), dayTimes(london.lat, london.lon, day + 1, mwl, false))
        assertEquals(false, fajr.computable)
        assertEquals(true, dhuhr.computable)
        // Maghrib ends where Isha starts, so it has no end either.
        assertEquals(false, maghrib.computable)
        assertEquals(false, isha.computable)
    }
}
