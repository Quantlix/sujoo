package com.quantlix.sujoo.core

import com.quantlix.sujoo.core.cities.City
import com.quantlix.sujoo.core.cities.DAY_MS
import com.quantlix.sujoo.core.cities.MINUTE_MS
import com.quantlix.sujoo.core.cities.cityById
import com.quantlix.sujoo.core.cities.epochDay
import com.quantlix.sujoo.core.times.Method
import com.quantlix.sujoo.core.times.methodById
import kotlin.math.abs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal fun utc(
    year: Int,
    month: Int,
    day: Int,
    hour: Int = 0,
    minute: Int = 0,
): Long = epochDay(year, month, day) * DAY_MS + (hour * 60 + minute) * MINUTE_MS

internal fun city(id: String): City = assertNotNull(cityById(id), id)

internal fun method(id: String): Method = assertNotNull(methodById(id), id)

/** Asserts a boundary reads [expected] (`HH:mm`) on the city's clock, within a minute. */
internal fun assertClock(
    expected: String,
    city: City,
    actual: Long?,
) {
    val got = city.zone.clock(assertNotNull(actual, "expected $expected, got no time"))

    fun minutes(clock: String) = clock.substringBefore(':').toInt() * 60 + clock.substringAfter(':').toInt()
    assertTrue(abs(minutes(expected) - minutes(got)) <= 1, "expected $expected ±1 min in ${city.name}, got $got")
}
