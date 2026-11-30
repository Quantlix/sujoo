@file:OptIn(ExperimentalJsExport::class)

package com.quantlix.sujoo.core

import com.quantlix.sujoo.core.cities.CITIES
import com.quantlix.sujoo.core.cities.CustomPlace
import com.quantlix.sujoo.core.cities.ZONES
import com.quantlix.sujoo.core.cities.Zone
import com.quantlix.sujoo.core.events.Event
import com.quantlix.sujoo.core.settings.OfficeHours
import com.quantlix.sujoo.core.settings.WEEKDAY_KEYS
import com.quantlix.sujoo.core.times.METHODS
import com.quantlix.sujoo.core.times.suggestMethod
import com.quantlix.sujoo.core.snooze.resolveSnooze as resolveSnoozeMinutes

// The web binding. Everything crossing it is a plain object, string or number, with instants as milliseconds in a
// JS number, because the result goes straight into runtime.sendMessage, storage.local and alarms.create.

private fun obj(vararg fields: Pair<String, Any?>): dynamic {
    val o: dynamic = js("({})")
    for ((key, value) in fields) o[key] = value
    return o
}

@JsExport
fun cities(): Array<dynamic> =
    CITIES
        .map { city ->
            val suggestion = suggestMethod(city.country)
            obj(
                "id" to city.id,
                "name" to city.name,
                "country" to city.countryName,
                "suggestedMethod" to suggestion?.methodId,
                "suggestedHanafi" to suggestion?.asrHanafi,
            )
        }.toTypedArray()

@JsExport
fun methods(): Array<dynamic> = METHODS.map { obj("id" to it.id, "name" to it.name) }.toTypedArray()

/** The bundled time zones, for a typed-in place whose zone the user must choose (never the device's zone). */
@JsExport
fun zones(): Array<String> = ZONES.map { it.id }.toTypedArray()

/** Every day key, Sunday first, so a page can build day chips in the same order the core stores them. */
@JsExport
fun weekdays(): Array<String> = WEEKDAY_KEYS.toTypedArray()

/** A typed-in place's stored line, or "" when the coordinates or zone are not valid. */
@JsExport
fun customPlaceLine(
    name: String,
    lat: Double,
    lon: Double,
    zoneId: String,
): String =
    CustomPlace
        .validate(name, lat, lon, zoneId)
        .getOrNull()
        ?.encode()
        .orEmpty()

/** A typed-in place's stable id, or "" when it is not valid. The page uses it as the saved `cityId`. */
@JsExport
fun customPlaceId(
    name: String,
    lat: Double,
    lon: Double,
    zoneId: String,
): String =
    CustomPlace
        .validate(name, lat, lon, zoneId)
        .getOrNull()
        ?.id
        .orEmpty()

/** Office hours as the stored line, or "" for "any time". Throws nothing: an invalid block returns "". */
@JsExport
fun officeHoursLine(blocks: Array<dynamic>): String {
    val parsed =
        blocks.mapNotNull { raw ->
            val days = (raw.days as Array<dynamic>).mapNotNull { WEEKDAY_KEYS.indexOf(it as String).takeIf { i -> i >= 0 } }.toSet()
            val from = OfficeHours.minutesOf(raw.from as String) ?: return@mapNotNull null
            val to = OfficeHours.minutesOf(raw.to as String) ?: return@mapNotNull null
            OfficeHours.validate(days, from, to).getOrNull()
        }
    return if (parsed.isEmpty()) "" else OfficeHours(parsed).encode()
}

/** One event as the line the shell stores. */
@JsExport
fun eventLine(
    seq: Double,
    t: Double,
    type: String,
    instanceId: String,
    until: Double,
): String = Event(seq.toLong(), t.toLong(), type, instanceId, until.toLong()).encode()

/** At tap time: the minutes to snooze for, or 0 when no duration is left. */
@JsExport
fun resolveSnooze(
    now: Double,
    requestedMin: Int,
    windowEnd: Double,
): Int = resolveSnoozeMinutes(now.toLong(), requestedMin, windowEnd.toLong()) ?: 0

private fun row(
    row: Row?,
    zone: Zone,
): dynamic =
    row?.let {
        obj(
            "id" to it.instance.id,
            "prayer" to it.instance.prayer.key,
            "state" to it.state.name,
            "computable" to it.instance.computable,
            "start" to it.instance.start.toDouble(),
            "end" to it.instance.end.toDouble(),
            "startClock" to it.startClock,
            "endClock" to it.endClock,
            "snoozeClock" to if (it.status.snoozeUntil > 0) zone.clock(it.status.snoozeUntil) else "",
            "snoozeOptions" to it.snoozeOptions.toTypedArray(),
            "dueId" to it.dueId,
            "outsideOfficeHours" to it.outsideOfficeHours,
        )
    }

/**
 * The render and scheduling model, or null when the settings name an unknown place or method. [customPlace] is the stored line from
 * [customPlaceLine], empty for a bundled city. [officeHours] is the stored line from [officeHoursLine], empty for any time.
 */
@JsExport
fun view(
    cityId: String,
    methodId: String,
    asrHanafi: Boolean,
    offsetMin: Int,
    events: Array<String>,
    delivered: Array<String>,
    now: Double,
    customPlace: String = "",
    officeHours: String = "",
): dynamic {
    val settings =
        Settings(
            cityId = cityId,
            methodId = methodId,
            asrHanafi = asrHanafi,
            offsetMin = offsetMin,
            officeHours = OfficeHours.decode(officeHours),
            customPlace = CustomPlace.decode(customPlace)?.takeIf { it.id == cityId },
        )
    val model = view(settings, events.mapNotNull(Event::parse), now.toLong()) ?: return null
    val zone = model.city.zone
    return obj(
        "city" to model.city.name,
        "method" to model.method.name,
        "civilDate" to model.civilDate,
        "weekday" to model.weekday,
        "carryOver" to model.carryOver.map { row(it, zone) }.toTypedArray(),
        "today" to model.today.map { row(it, zone) }.toTypedArray(),
        "current" to row(model.current, zone),
        "next" to row(model.next, zone),
        "remind" to row(model.reminder(delivered.asList()), zone),
        "intents" to model.intents.map { obj("id" to it.id, "at" to it.at.toDouble(), "instanceId" to it.instanceId) }.toTypedArray(),
        "nextChangeAt" to model.nextChangeAt.toDouble(),
        "officeHours" to (model.officeHours?.summary() ?: ""),
    )
}
