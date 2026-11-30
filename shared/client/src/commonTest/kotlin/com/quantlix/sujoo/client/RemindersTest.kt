package com.quantlix.sujoo.client

import com.quantlix.sujoo.core.Settings
import com.quantlix.sujoo.core.cities.CustomPlace
import com.quantlix.sujoo.core.cities.DAY_MS
import com.quantlix.sujoo.core.cities.MINUTE_MS
import com.quantlix.sujoo.core.cities.epochDay
import com.quantlix.sujoo.core.events.State
import com.quantlix.sujoo.core.settings.OfficeHours
import com.quantlix.sujoo.core.settings.WorkHours
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The orchestrator against a store in memory and a clock the test moves: Lahore on 26 November 2026. */
class RemindersTest {
    private class MemoryStore : Store {
        val values = mutableMapOf<String, String>()
        val log = mutableListOf<String>()

        override fun get(key: String) = values[key]

        override fun put(
            key: String,
            value: String,
        ) {
            values[key] = value
        }

        override fun events() = log.toList()

        override fun append(event: String) {
            log += event
        }
    }

    private val store = MemoryStore()
    private val shown = mutableListOf<String>()
    private var now = lahore(13, 30)
    private val settings = Settings("pk-lahore", "karachi", asrHanafi = true, offsetMin = 0)

    private fun lahore(
        hour: Int,
        minute: Int = 0,
    ) = epochDay(2026, 11, 26) * DAY_MS + (hour * 60 + minute - 300) * MINUTE_MS

    private fun start() = Reminders(store, { now }) { title, _ -> shown.add(title) }

    @Test
    fun nothingHappensUntilACityIsChosen() {
        val reminders = start()
        assertEquals(Long.MAX_VALUE, reminders.tick())
        assertNull(reminders.view)
        assertEquals(emptyList(), shown)
    }

    @Test
    fun anOpenWindowRemindsOnceAndNeverAgainAfterARestart() {
        val reminders = start()
        reminders.save(settings)
        assertEquals(listOf("Dhuhr is open"), shown)
        reminders.tick()
        reminders.tick()
        // The delivery log is stored, so starting again at sign-in does not repeat it.
        start().tick()
        assertEquals(listOf("Dhuhr is open"), shown)
        assertEquals(settings.cityId, start().settings?.cityId)
    }

    @Test
    fun aReminderArrivesAsItsWindowOpens() {
        val reminders = start()
        reminders.save(settings)
        now = reminders.tick()
        reminders.tick()
        assertEquals(listOf("Dhuhr is open", "Asr has begun"), shown)
    }

    /** Asleep from before Dhuhr until Asr is open gives one reminder, for Asr only. */
    @Test
    fun wakingAfterSleepShowsOneReminderForTheOpenWindow() {
        now = lahore(10)
        val reminders = start()
        reminders.save(settings)
        assertEquals(emptyList(), shown)
        now = lahore(16)
        reminders.tick()
        assertEquals(listOf("Asr is open"), shown)
    }

    @Test
    fun snoozeRemindsAgainAndPrayedEndsIt() {
        val reminders = start()
        reminders.save(settings)
        val dhuhr = assertNotNull(reminders.view?.current)
        reminders.snooze(dhuhr, 10)
        assertEquals(State.SNOOZED, reminders.view?.current?.state)
        assertEquals(now + 10 * MINUTE_MS, reminders.tick())
        now += 10 * MINUTE_MS
        reminders.tick()
        assertEquals(listOf("Dhuhr is open", "Dhuhr is open"), shown)

        now += MINUTE_MS
        reminders.prayed(assertNotNull(reminders.view?.current))
        assertEquals(State.PRAYED, reminders.view?.current?.state)
        // One physical tap is one event: a second tap within 300 ms is dropped.
        reminders.undo(assertNotNull(reminders.view?.current))
        assertEquals(State.PRAYED, reminders.view?.current?.state)
        now += MINUTE_MS
        reminders.undo(assertNotNull(reminders.view?.current))
        assertEquals(State.DUE, reminders.view?.current?.state)
        // Undo never fires a reminder by itself.
        assertEquals(2, shown.size)
        assertEquals(3, store.log.size)
    }

    @Test
    fun aStaleSnoozeTapNeverPassesTheWindowEnd() {
        val reminders = start()
        reminders.save(settings)
        val dhuhr = assertNotNull(reminders.view?.current)
        // The buttons were drawn at 13:30; the tap lands five minutes before the window ends.
        now = dhuhr.instance.end - 5 * MINUTE_MS
        reminders.snooze(dhuhr, 60)
        assertEquals(emptyList(), store.log)
        assertEquals(State.DUE, reminders.view?.current?.state)
    }

    @Test
    fun theTestReminderArrivesAMinuteLater() {
        val reminders = start()
        reminders.testReminder()
        assertEquals(now + MINUTE_MS, reminders.tick())
        now += MINUTE_MS
        reminders.tick()
        assertEquals(listOf("Sujoo test reminder"), shown)
        assertEquals(0, reminders.testAt)
    }

    /** A reminder that could not be shown, because the tray icon is not there yet, is owed again on the next tick. */
    @Test
    fun aReminderThatCouldNotBeShownIsTriedAgain() {
        var ready = false
        val reminders = Reminders(store, { now }) { title, _ -> ready && shown.add(title) }
        reminders.save(settings)
        reminders.tick()
        assertEquals(emptyList(), shown)
        assertNull(store.values["delivered"])
        ready = true
        reminders.tick()
        reminders.tick()
        assertEquals(listOf("Dhuhr is open"), shown)
    }

    @Test
    fun damagedStoredDataIsSkippedNotFatal() {
        store.values["settings"] = "nowhere|karachi|hanafi|0"
        store.log += listOf("not an event", "1|x|prayed|a|0")
        val reminders = start()
        assertNull(reminders.settings)
        reminders.save(settings)
        assertTrue(shown.isNotEmpty())
    }

    /** Office hours and a typed-in place are stored beside the settings line and come back on the next start. */
    @Test
    fun officeHoursAndATypedInPlaceSurviveARestart() {
        val place = assertNotNull(CustomPlace.validate("My office", 24.8607, 67.0011, "Asia/Karachi").getOrNull())
        val hours = OfficeHours(listOf(WorkHours(setOf(1, 2, 3, 4, 5), 9 * 60, 18 * 60)))
        val reminders = start()
        reminders.save(Settings(place.id, "karachi", asrHanafi = true, offsetMin = 5, officeHours = hours, customPlace = place))

        val again = assertNotNull(start().settings)
        assertEquals(place.id, again.cityId)
        assertEquals("My office", again.customPlace?.name)
        assertEquals(hours.summary(), again.officeHours?.summary())
        assertEquals(5, again.offsetMin)
        // The four-field settings line is unchanged, so an older build still reads the city, method, school and offset.
        assertEquals("${place.id}|karachi|hanafi|5", store.values["settings"])

        // Turning office hours off and choosing a bundled city clears both extra keys.
        start().save(Settings("pk-lahore", "karachi", asrHanafi = true, offsetMin = 0))
        assertEquals("", store.values["officeHours"])
        assertEquals("", store.values["place"])
        assertNull(start().settings?.officeHours)
        assertNull(start().settings?.customPlace)
    }

    /** A typed-in place whose stored line is missing must not resurrect the app on a broken city id. */
    @Test
    fun aTypedInPlaceWithoutItsCoordinatesIsIgnored() {
        store.values["settings"] = "custom:Asia-Karachi:248606:670011|karachi|hanafi|0"
        store.values["place"] = ""
        assertNull(start().settings)
    }
}
