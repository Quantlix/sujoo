package com.quantlix.sujoo.core.times

import com.quantlix.sujoo.core.cities.DAY_MS
import com.quantlix.sujoo.core.cities.MINUTE_MS
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

private const val RAD = PI / 180
private const val HORIZON = -0.833 // sunrise and sunset: refraction plus the sun's radius, at sea level

private fun sinD(deg: Double) = sin(deg * RAD)

private fun cosD(deg: Double) = cos(deg * RAD)

/** The sun's declination in degrees and the equation of time in minutes at a Julian day (NOAA solar calculator formulas, 1901–2099). */
internal fun sun(julianDay: Double): Pair<Double, Double> {
    val t = (julianDay - 2_451_545.0) / 36_525
    val meanLong = (280.46646 + t * (36_000.76983 + 0.0003032 * t)).mod(360.0)
    val anomaly = 357.52911 + t * (35_999.05029 - 0.0001537 * t)
    val ecc = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
    val centre =
        sinD(anomaly) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sinD(2 * anomaly) * (0.019993 - 0.000101 * t) +
            sinD(3 * anomaly) * 0.000289
    val omega = 125.04 - 1934.136 * t
    val apparentLong = meanLong + centre - 0.00569 - 0.00478 * sinD(omega)
    val obliquity = 23 + (26 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60) / 60 + 0.00256 * cosD(omega)
    val y = tan(obliquity / 2 * RAD).let { it * it }
    val eqTime =
        4 / RAD * (
            y * sinD(2 * meanLong) - 2 * ecc * sinD(anomaly) + 4 * ecc * y * sinD(anomaly) * cosD(2 * meanLong) -
                0.5 * y * y * sinD(4 * meanLong) - 1.25 * ecc * ecc * sinD(2 * anomaly)
        )
    return asin(sinD(obliquity) * sinD(apparentLong)) / RAD to eqTime
}

/** A day's boundaries as UTC milliseconds, rounded per the method. Null means the sun never reaches that altitude on that day. */
class DayTimes(
    val fajr: Long?,
    val sunrise: Long?,
    val dhuhr: Long?,
    val asr: Long?,
    val sunset: Long?,
    val maghrib: Long?,
    val isha: Long?,
)

/**
 * The boundaries of the civil date [epochDay] at a place. They are anchored on that date's solar noon, so an Isha that
 * falls after local midnight still belongs to [epochDay].
 */
fun dayTimes(
    lat: Double,
    lon: Double,
    epochDay: Long,
    method: Method,
    asrHanafi: Boolean,
): DayTimes {
    // Hours UT from 0h UT of the date; [side] is -1 before solar noon, +1 after, 0 for noon itself.
    fun at(
        side: Int,
        adjustMin: Int = 0,
        altitude: (declination: Double) -> Double = { HORIZON },
    ): Long? {
        var hours = 12 - lon / 15
        repeat(3) {
            val (declination, eqTime) = sun(epochDay + 2_440_587.5 + hours / 24)
            val cosHourAngle = (sinD(altitude(declination)) - sinD(lat) * sinD(declination)) / (cosD(lat) * cosD(declination))
            // No silent bound: an unreachable altitude is reported, never clamped (invariant I4).
            if (side != 0 && cosHourAngle !in -1.0..1.0) return null
            hours = 12 - lon / 15 - eqTime / 60 + if (side == 0) 0.0 else side * acos(cosHourAngle) / RAD / 15
        }
        val minutes = (epochDay * DAY_MS + hours * 3_600_000) / MINUTE_MS + adjustMin
        return (if (method.roundUp) ceil(minutes) else floor(minutes + 0.5)).toLong() * MINUTE_MS
    }

    val shadow = if (asrHanafi) 2 else 1
    val maghrib = if (method.maghribAngle > 0) at(1) { -method.maghribAngle } else at(1, method.maghribAdj)
    return DayTimes(
        fajr = at(-1) { -method.fajrAngle },
        sunrise = at(-1, method.sunriseAdj),
        dhuhr = at(0, method.dhuhrAdj),
        asr = at(1, method.asrAdj) { declination -> atan(1 / (shadow + tan(abs(lat - declination) * RAD))) / RAD },
        sunset = at(1),
        maghrib = maghrib,
        isha = if (method.ishaMin > 0) maghrib?.plus(method.ishaMin * MINUTE_MS) else at(1) { -method.ishaAngle },
    )
}
