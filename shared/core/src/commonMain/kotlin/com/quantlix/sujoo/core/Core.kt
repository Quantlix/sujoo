package com.quantlix.sujoo.core

import com.quantlix.sujoo.core.cities.City
import com.quantlix.sujoo.core.cities.CustomPlace
import com.quantlix.sujoo.core.cities.DAY_MS
import com.quantlix.sujoo.core.cities.cityById
import com.quantlix.sujoo.core.cities.isoDate
import com.quantlix.sujoo.core.cities.weekday
import com.quantlix.sujoo.core.events.Event
import com.quantlix.sujoo.core.events.State
import com.quantlix.sujoo.core.events.Status
import com.quantlix.sujoo.core.events.fold
import com.quantlix.sujoo.core.planner.Intent
import com.quantlix.sujoo.core.planner.dueId
import com.quantlix.sujoo.core.planner.pending
import com.quantlix.sujoo.core.settings.OfficeHours
import com.quantlix.sujoo.core.snooze.snoozeOptions
import com.quantlix.sujoo.core.times.Method
import com.quantlix.sujoo.core.times.dayTimes
import com.quantlix.sujoo.core.times.methodById
import com.quantlix.sujoo.core.windows.Instance
import com.quantlix.sujoo.core.windows.prayerDay
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

/** Exported so every target and web consumer links against one real core symbol. */
@OptIn(ExperimentalJsExport::class)
@JsExport
fun coreVersion(): String = "0.0.0"

class Settings(
    val cityId: String,
    val methodId: String,
    val asrHanafi: Boolean,
    /** Minutes after a window opens at which its reminder is due. */
    val offsetMin: Int,
    /** When set, a first reminder that lands outside these hours is not due. A snooze still fires. */
    val officeHours: OfficeHours? = null,
    /** When the chosen place is typed in rather than bundled, its coordinates and zone. Null for a bundled city. */
    val customPlace: CustomPlace? = null,
) {
    /**
     * The same method, school, offset and hours, for another place. A city switch keeps the calculation and starts a fresh day if
     * the civil date changed. A typed-in place is dropped, because its coordinates do not carry over.
     */
    fun withCity(id: String): Settings = Settings(id, methodId, asrHanafi, offsetMin, officeHours, customPlace = null)

    /** The same settings with another place typed in; its id becomes the active one. */
    fun withPlace(place: CustomPlace): Settings = Settings(place.id, methodId, asrHanafi, offsetMin, officeHours, customPlace = place)
}

/** One prayer instance as a shell shows it. The clock strings are the city's wall time, so no shell ever formats with the device zone. */
class Row(
    val instance: Instance,
    val status: Status,
    /** Set while the reminder is due: see [View.reminder]. */
    val dueId: String?,
    /** Valid snooze minutes right now. Empty unless the reminder is due. */
    val snoozeOptions: List<Int>,
    val startClock: String,
    val endClock: String,
    /** True when office hours are set and this window's first reminder would land outside them, so no reminder is planned. */
    val outsideOfficeHours: Boolean = false,
) {
    val state get() = status.state
}

/** Everything a shell renders and schedules, derived from the settings, the user's events and `now`. */
class View(
    val city: City,
    val method: Method,
    /** Today in the city's zone: derived on every call, so nothing has to run at midnight. */
    val civilDate: String,
    /** 0 = Sunday. */
    val weekday: Int,
    /** Windows of yesterday's prayer day that are still open, in practice Isha after midnight. */
    val carryOver: List<Row>,
    val today: List<Row>,
    /** The window that is open now, if any. */
    val current: Row?,
    /** The next window to open. */
    val next: Row?,
    /** The desired reminders for the next two days, sorted by `(at, id)`. */
    val intents: List<Intent>,
    /** The next instant at which any state above changes. */
    val nextChangeAt: Long,
    /** The office hours in effect, or null when reminders arrive for every prayer, all day. */
    val officeHours: OfficeHours? = null,
) {
    /**
     * The one reminder to show now, or null. It is the open window's latest passed reminder unless [delivered] already holds it, so
     * waking after sleep shows one reminder for the open window and nothing for windows that closed meanwhile.
     */
    fun reminder(delivered: Collection<String>): Row? = current?.takeIf { it.dueId != null && it.dueId !in delivered }
}

private val NOT_CLOSED = setOf(State.UPCOMING, State.OPEN, State.DUE, State.SNOOZED, State.PRAYED)

/** The place the settings name, bundled or typed in. Null when the settings are unknown or a custom place is invalid. */
fun placeOf(settings: Settings): City? = settings.customPlace?.takeIf { it.id == settings.cityId }?.toCity() ?: cityById(settings.cityId)

/** Null when the settings name an unknown city or method. */
fun view(
    settings: Settings,
    events: List<Event>,
    now: Long,
): View? {
    val city = placeOf(settings) ?: return null
    val method = methodById(settings.methodId) ?: return null
    val zone = city.zone
    val today = zone.localDay(now)
    val times = (today - 1..today + 3).associateWith { dayTimes(city.lat, city.lon, it, method, settings.asrHanafi) }
    val eventsOf = events.groupBy { it.instanceId }
    val offsetMin = settings.offsetMin.coerceIn(0, 120)
    val officeHours = settings.officeHours?.takeUnless { it.isEmpty }
    // A reminder is due only if its instant is inside office hours, read in the city's wall clock, never the device's.
    val openAt: (Long) -> Boolean = { instant ->
        officeHours == null || officeHours.isOpenAt(zone.localDay(instant).let(::weekday), zone.minuteOfDay(instant))
    }

    fun rows(day: Long) =
        prayerDay(city, day, times.getValue(day), times.getValue(day + 1)).map { instance ->
            val status = fold(instance, eventsOf[instance.id].orEmpty(), offsetMin, now, openAt)
            val reminderAt = (instance.start + offsetMin * 60_000L).takeIf { it < instance.end }
            Row(
                instance = instance,
                status = status,
                dueId = dueId(instance, status),
                snoozeOptions = if (status.state == State.DUE) snoozeOptions(now, instance.end) else emptyList(),
                startClock = if (instance.computable) zone.clock(instance.start) else "",
                endClock = if (instance.computable) zone.clock(instance.end) else "",
                outsideOfficeHours = officeHours != null && reminderAt != null && !openAt(reminderAt),
            )
        }

    val days = (today - 1..today + 2).associateWith(::rows)
    val all = days.values.flatten()
    return View(
        city = city,
        method = method,
        civilDate = isoDate(today),
        weekday = weekday(today),
        carryOver = days.getValue(today - 1).filter { it.state in NOT_CLOSED },
        today = days.getValue(today),
        current = all.firstOrNull { it.instance.computable && now >= it.instance.start && now < it.instance.end },
        next = all.filter { it.instance.computable && it.instance.start > now }.minByOrNull { it.instance.start },
        intents = all.mapNotNull { pending(it.instance, it.status) }.sortedWith(compareBy({ it.at }, { it.id })),
        nextChangeAt =
            all
                .flatMap { listOf(it.instance.start, it.status.reminderAt, it.status.snoozeUntil, it.instance.end) }
                .filter { it > now }
                .minOrNull() ?: (now + DAY_MS),
        officeHours = officeHours,
    )
}
