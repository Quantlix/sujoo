package com.quantlix.sujoo.core.cities

const val MINUTE_MS = 60_000L
const val DAY_MS = 86_400_000L

/** Days since 1970-01-01 of a proleptic Gregorian date. */
fun epochDay(
    year: Int,
    month: Int,
    day: Int,
): Long {
    val y = if (month <= 2) year - 1 else year
    val era = y.floorDiv(400)
    val yearOfEra = y - era * 400
    val dayOfYear = (153 * (if (month > 2) month - 3 else month + 9) + 2) / 5 + day - 1
    return era * 146_097L + yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear - 719_468
}

/** Year, month and day of an epoch day. */
fun civil(epochDay: Long): Triple<Int, Int, Int> {
    val z = epochDay + 719_468
    val era = z.floorDiv(146_097L)
    val dayOfEra = (z - era * 146_097).toInt()
    val yearOfEra = (dayOfEra - dayOfEra / 1460 + dayOfEra / 36_524 - dayOfEra / 146_096) / 365
    val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
    val mp = (5 * dayOfYear + 2) / 153
    val month = if (mp < 10) mp + 3 else mp - 9
    val year = yearOfEra + era.toInt() * 400 + (if (month <= 2) 1 else 0)
    return Triple(year, month, dayOfYear - (153 * mp + 2) / 5 + 1)
}

/** The civil date of an epoch day as `YYYY-MM-DD`. */
fun isoDate(epochDay: Long): String = civil(epochDay).let { (year, month, day) -> "${pad(year, 4)}-${pad(month)}-${pad(day)}" }

/** 0 = Sunday. 1970-01-01 was a Thursday. */
fun weekday(epochDay: Long): Int = (epochDay + 4).mod(7)

private fun pad(
    n: Int,
    width: Int = 2,
) = n.toString().padStart(width, '0')

/** One daylight-saving switch in POSIX TZ form: the [week]th [weekday] (0 = Sunday; week 5 means the last) of [month], [minute] minutes of wall time after midnight. */
class Switch(
    val month: Int,
    val week: Int,
    val weekday: Int,
    val minute: Int,
) {
    fun utcMs(
        year: Int,
        wallOffsetMin: Int,
    ): Long {
        val first = epochDay(year, month, 1)
        var day = first + (weekday - weekday(first)).mod(7) + 7 * (week - 1)
        if (day >= epochDay(year + month / 12, month % 12 + 1, 1)) day -= 7
        return day * DAY_MS + (minute - wallOffsetMin) * MINUTE_MS
    }
}

/**
 * Pinned time-zone rules, so the device's zone and tz data never decide a prayer day.
 * shortcut: holds only each zone's current rule (what a TZif footer carries), no history; replace with a full tzdb reader.
 */
class Zone(
    val id: String,
    val offsetMin: Int,
    private val dstOn: Switch? = null,
    private val dstOff: Switch? = null,
) {
    fun offsetMinAt(utcMs: Long): Int {
        if (dstOn == null || dstOff == null) return offsetMin
        val year = civil((utcMs + offsetMin * MINUTE_MS).floorDiv(DAY_MS)).first
        val on = dstOn.utcMs(year, offsetMin)
        val off = dstOff.utcMs(year, offsetMin + 60)
        // Southern zones switch on late in the year and off early in the next.
        val dst = if (on < off) utcMs in on..<off else utcMs >= on || utcMs < off
        return if (dst) offsetMin + 60 else offsetMin
    }

    /** The civil date at an instant in this zone, as an epoch day. */
    fun localDay(utcMs: Long): Long = (utcMs + offsetMinAt(utcMs) * MINUTE_MS).floorDiv(DAY_MS)

    /** Wall-clock time in this zone as `HH:mm`. */
    fun clock(utcMs: Long): String = clockLabel(minuteOfDay(utcMs))

    /** Minutes after local midnight in this zone, 0..1439. */
    fun minuteOfDay(utcMs: Long): Int = (utcMs.floorDiv(MINUTE_MS) + offsetMinAt(utcMs)).mod(1440L).toInt()
}

/** Minutes after midnight as `HH:mm`; 1440 is `24:00`, the end of a work window. */
fun clockLabel(minutes: Int): String {
    val clamped = minutes.coerceIn(0, 1440)
    return "${pad(clamped / 60)}:${pad(clamped % 60)}"
}
