package com.quantlix.sujoo.core.times

/**
 * One row of the Sujoo method table, as documented by its named source. No row is "correct".
 * Angles are the sun's depression in degrees; `*Adj` are the method's own minute offsets.
 */
class Method(
    val id: String,
    val name: String,
    val fajrAngle: Double,
    val ishaAngle: Double = 0.0,
    /** When above 0, Isha is this many minutes after Maghrib instead of [ishaAngle]. */
    val ishaMin: Int = 0,
    /** When above 0, Maghrib is at this depression instead of sunset. */
    val maghribAngle: Double = 0.0,
    val sunriseAdj: Int = 0,
    val dhuhrAdj: Int = 0,
    val asrAdj: Int = 0,
    val maghribAdj: Int = 0,
    val roundUp: Boolean = false,
)

/**
 * Only the rows this engine computes in full. Left out until their rule exists: Umm al-Qura and Qatar (Ramadan Isha needs the
 * Hijri date), Moonsighting Committee (seasonal curve), JAKIM (Fajr angle open) and custom angles.
 */
val METHODS =
    listOf(
        Method("karachi", "University of Islamic Sciences, Karachi", 18.0, 18.0),
        Method("mwl", "Muslim World League", 18.0, 17.0, dhuhrAdj = 1),
        Method("isna", "Islamic Society of North America", 15.0, 15.0, dhuhrAdj = 1),
        Method("egyptian", "Egyptian General Authority of Survey", 19.5, 17.5, dhuhrAdj = 1),
        Method("diyanet", "Diyanet, Türkiye", 18.0, 17.0, sunriseAdj = -7, dhuhrAdj = 5, asrAdj = 4, maghribAdj = 7),
        Method("kemenag", "Kemenag, Indonesia", 20.0, 18.0),
        Method("muis", "MUIS, Singapore", 20.0, 18.0, dhuhrAdj = 1, roundUp = true),
        Method("dubai", "Dubai", 18.2, 18.2, sunriseAdj = -3, dhuhrAdj = 3, asrAdj = 3, maghribAdj = 3),
        Method("gulf", "Gulf Region", 19.5, ishaMin = 90),
        Method("kuwait", "Kuwait", 18.0, 17.5),
        Method("tehran", "Institute of Geophysics, Tehran", 17.7, 14.0, maghribAngle = 4.5),
        Method("jafari", "Shia Ithna-Ashari, Leva Institute, Qum", 16.0, 14.0, maghribAngle = 4.0),
        Method("france_uoif", "UOIF, France (12°)", 12.0, 12.0),
        Method("france_15", "France (15°)", 15.0, 15.0),
        Method("france_gmp", "Grande Mosquée de Paris (18°)", 18.0, 18.0),
        Method("russia", "Spiritual Administration of Muslims of Russia", 16.0, 15.0),
    )

fun methodById(id: String): Method? = METHODS.firstOrNull { it.id == id }

/** A first-run suggestion only, never a ruling: the country rows that name one method. Every row awaits religious advisory review. */
class Suggestion(
    val methodId: String,
    val asrHanafi: Boolean,
)

fun suggestMethod(country: String): Suggestion? =
    when (country) {
        "PK", "IN", "BD", "AF" -> Suggestion("karachi", asrHanafi = true)
        "ID" -> Suggestion("kemenag", asrHanafi = false)
        "TR" -> Suggestion("diyanet", asrHanafi = false)
        "AE" -> Suggestion("dubai", asrHanafi = false)
        "EG" -> Suggestion("egyptian", asrHanafi = false)
        "IR" -> Suggestion("tehran", asrHanafi = false)
        else -> null
    }
