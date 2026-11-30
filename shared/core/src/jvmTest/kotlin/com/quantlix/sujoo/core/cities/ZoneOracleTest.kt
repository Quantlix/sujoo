package com.quantlix.sujoo.core.cities

import java.time.Instant
import java.time.ZoneId
import java.time.zone.ZoneRulesProvider
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Checks the hand-written zone rules against the JDK's tz database, hour by hour for five years. The JDK is only the oracle here:
 * the engine itself never reads platform tz data.
 */
class ZoneOracleTest {
    @Test
    fun everyBundledZoneMatchesTheJdkForFiveYears() {
        val tzdata = ZoneRulesProvider.getVersions("UTC").lastKey()
        println("ZoneOracleTest: JDK ${Runtime.version()} tzdata $tzdata")
        val hour = 3_600_000L
        for (zone in CITIES.map { it.zone }.distinctBy { it.id }) {
            val rules = ZoneId.of(zone.id).rules
            for (t in epochDay(2026, 1, 1) * DAY_MS until epochDay(2031, 1, 1) * DAY_MS step hour) {
                val expected = rules.getOffset(Instant.ofEpochMilli(t)).totalSeconds / 60
                assertEquals(expected, zone.offsetMinAt(t), "${zone.id} at ${Instant.ofEpochMilli(t)} (tzdata $tzdata)")
            }
        }
    }
}
