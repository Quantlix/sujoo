package com.quantlix.sujoo.core.cities

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A place the user typed in themselves: exact coordinates and a time zone, for someone whose town is not on the bundled list.
 * It is not a ruling about anything, just a location, so it takes the same path as a bundled [City] once resolved.
 *
 * [id] is derived from the coordinates and the zone, never the name, so renaming a place keeps its prayer instances and event log
 * intact. Coordinates are held to four decimals (roughly 11 m), and never fewer than three.
 */
class CustomPlace(
    val name: String,
    val lat: Double,
    val lon: Double,
    val zoneId: String,
) {
    /** Stable, parseable, and free of `/` so it can be the first segment of a prayer-instance id. */
    val id: String get() = customPlaceId(lat, lon, zoneId)

    /** Null when the coordinates or the zone are not valid: stored data is a trust boundary. */
    fun toCity(): City? {
        val zone = zoneById(zoneId) ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        val label = name.trim().ifEmpty { "My place" }
        return City(id, label, "", lat, lon, zone)
    }

    /** `name|lat|lon|zoneId`. The name never contains a separator; see [validate]. */
    fun encode(): String = "${name.trim()}|$lat|$lon|$zoneId"

    companion object {
        /**
         * `custom:<zoneSlug>:<latE4>:<lonE4>`, e.g. `custom:Asia-Karachi:248606:670011`. The zone's `/` becomes `-` so the id is a
         * single path segment: a prayer instance is `cityId/civilDate/prayer`, and the id must never add a slash of its own.
         */
        fun customPlaceId(
            lat: Double,
            lon: Double,
            zoneId: String,
        ): String = "custom:${zoneSlug(zoneId)}:${(lat * 10_000).roundToInt()}:${(lon * 10_000).roundToInt()}"

        private fun zoneSlug(zoneId: String): String = zoneId.replace('/', '-')

        /** The bundled zone a slug names, or null. Only the bundled zones are ever valid. */
        private fun zoneForSlug(slug: String): Zone? = zoneById(slug.replace('-', '/'))

        fun decode(value: String?): CustomPlace? {
            if (value.isNullOrBlank()) return null
            val fields = value.split('|')
            if (fields.size != 4) return null
            val lat = fields[1].toDoubleOrNull() ?: return null
            val lon = fields[2].toDoubleOrNull() ?: return null
            return validate(fields[0], lat, lon, fields[3]).getOrNull()
        }

        /** A name may not carry a separator, and the zone must be one the engine bundles (never the device's tz data). */
        fun validate(
            name: String,
            lat: Double,
            lon: Double,
            zoneId: String,
        ): Result<CustomPlace> {
            val label = name.trim()
            if (label.isEmpty()) return Result.failure(IllegalArgumentException("Give this place a name."))
            if (label.length > 60) return Result.failure(IllegalArgumentException("Use a shorter name."))
            if ('|' in label || ';' in label) return Result.failure(IllegalArgumentException("Use a plain name."))
            if (lat !in -90.0..90.0) return Result.failure(IllegalArgumentException("Latitude is between -90 and 90."))
            if (lon !in -180.0..180.0) return Result.failure(IllegalArgumentException("Longitude is between -180 and 180."))
            if (zoneById(zoneId) == null) return Result.failure(IllegalArgumentException("Pick a time zone."))
            return Result.success(CustomPlace(label, lat, lon, zoneId))
        }

        /** The zone a stored custom-place id names, if any, so a shell can show the zone without the settings' place line. */
        fun zoneOfId(id: String): Zone? {
            val fields = id.split(':')
            return if (fields.size == 4 && fields[0] == "custom") zoneForSlug(fields[1]) else null
        }
    }
}

/** Great-circle distance in kilometres, for the nearest-city suggestion. */
fun distanceKm(
    lat1: Double,
    lon1: Double,
    lat2: Double,
    lon2: Double,
): Double {
    val dLat = (lat2 - lat1) * RAD
    val dLon = (lon2 - lon1) * RAD
    val a = sin(dLat / 2) * sin(dLat / 2) + cos(lat1 * RAD) * cos(lat2 * RAD) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * 6371.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
}

private const val RAD = 0.017453292519943295

/**
 * Offline city search: name, country and id, best match first. An empty query lists every bundled place, so a picker
 * can show the whole list and its search box narrows it. Ranking favours a name that starts with the query, then a word inside it.
 */
fun searchCities(
    query: String,
    limit: Int = 40,
): List<City> {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return CITIES.take(limit)
    return CITIES
        .mapNotNull { city ->
            val name = city.name.lowercase()
            val score =
                when {
                    name == needle -> 0
                    name.startsWith(needle) -> 1
                    name.split(' ', '-').any { it.startsWith(needle) } -> 2
                    name.contains(needle) -> 3
                    city.countryName.lowercase().contains(needle) -> 4
                    city.id.contains(needle) -> 5
                    else -> return@mapNotNull null
                }
            score to city
        }.sortedWith(compareBy({ it.first }, { it.second.name }))
        .take(limit)
        .map { it.second }
}

/**
 * The bundled cities closest to a coordinate, nearest first. This is how exact coordinates get a sensible time zone and a name
 * before the user confirms, without a network or a tz polygon table.
 */
fun nearestCities(
    lat: Double,
    lon: Double,
    limit: Int = 5,
): List<Pair<City, Double>> =
    CITIES
        .map { it to distanceKm(lat, lon, it.lat, it.lon) }
        .sortedBy { it.second }
        .take(limit)
