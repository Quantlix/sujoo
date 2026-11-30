package com.quantlix.sujoo.core.windows

import com.quantlix.sujoo.core.cities.City
import com.quantlix.sujoo.core.cities.isoDate
import com.quantlix.sujoo.core.times.DayTimes

enum class Prayer(
    val key: String,
) {
    FAJR("fajr"),
    DHUHR("dhuhr"),
    ASR("asr"),
    MAGHRIB("maghrib"),
    ISHA("isha"),
}

/** One prayer of one prayer day in one city. Its window is `[start, end)` in UTC milliseconds. */
class Instance(
    /** `cityId/civilDate/prayer`. */
    val id: String,
    val prayer: Prayer,
    val start: Long,
    val end: Long,
    /** False when a boundary can't be derived (invariant I4). Such an instance is never scheduled with a guessed time. */
    val computable: Boolean,
)

/**
 * The prayer day anchored on the civil date [epochDay]. The window ends are the adopted defaults, pending religious
 * advisory review: Fajr until sunrise, Dhuhr until Asr, Asr until sunset, Maghrib until Isha, Isha until the next Fajr.
 */
fun prayerDay(
    city: City,
    epochDay: Long,
    day: DayTimes,
    nextDay: DayTimes,
): List<Instance> {
    fun instance(
        prayer: Prayer,
        start: Long?,
        end: Long?,
    ) = Instance("${city.id}/${isoDate(epochDay)}/${prayer.key}", prayer, start ?: 0, end ?: 0, start != null && end != null && start < end)
    return listOf(
        instance(Prayer.FAJR, day.fajr, day.sunrise),
        instance(Prayer.DHUHR, day.dhuhr, day.asr),
        instance(Prayer.ASR, day.asr, day.sunset),
        instance(Prayer.MAGHRIB, day.maghrib, day.isha),
        instance(Prayer.ISHA, day.isha, nextDay.fajr),
    )
}
