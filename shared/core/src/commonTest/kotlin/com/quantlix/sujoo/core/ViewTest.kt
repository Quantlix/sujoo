package com.quantlix.sujoo.core

import com.quantlix.sujoo.core.cities.MINUTE_MS
import com.quantlix.sujoo.core.events.Event
import com.quantlix.sujoo.core.events.State
import com.quantlix.sujoo.core.planner.SNOOZE
import com.quantlix.sujoo.core.windows.Prayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The render and scheduling model for Lahore, with the reminder due as each window opens. */
class ViewTest {
    private val settings = Settings("pk-lahore", "karachi", asrHanafi = true, offsetMin = 0)

    /** A wall-clock time in Lahore (UTC+5) in November 2026. */
    private fun lahore(
        day: Int,
        hour: Int,
        minute: Int = 0,
    ) = utc(2026, 11, day, hour, minute) - 5 * 60 * MINUTE_MS

    private fun at(
        now: Long,
        vararg events: Event,
    ) = assertNotNull(view(settings, events.toList(), now))

    @Test
    fun todayIsDerivedInTheCityZone() {
        val view = at(lahore(26, 13, 30))
        assertEquals("2026-11-26", view.civilDate)
        assertEquals(4, view.weekday)
        assertEquals(Prayer.entries, view.today.map { it.instance.prayer })
        assertTrue(view.today.all { "/2026-11-26/" in it.instance.id })
        assertEquals(Prayer.DHUHR, view.current?.instance?.prayer)
        assertEquals(State.DUE, view.current?.state)
        assertEquals(Prayer.ASR, view.next?.instance?.prayer)
        // An unmarked window that has ended is only closed. Nothing says more, and yesterday's Isha is gone.
        assertEquals(State.CLOSED_UNMARKED, view.today.first().state)
        assertEquals(emptyList(), view.carryOver)
        // Dhuhr ends exactly where Asr starts, which is also the next instant anything changes.
        assertEquals(view.next?.instance?.start, view.current?.instance?.end)
        assertEquals(view.next?.instance?.start, view.nextChangeAt)
    }

    /** At 00:30 the new day is fresh and last night's Isha is still actionable. */
    @Test
    fun afterMidnightTodayIsFreshAndIshaCarriesOver() {
        val now = lahore(27, 0, 30)
        val view = at(now)
        assertEquals("2026-11-27", view.civilDate)
        assertTrue(view.today.all { it.state == State.UPCOMING })
        val isha = view.carryOver.single()
        assertEquals("pk-lahore/2026-11-26/isha", isha.instance.id)
        assertEquals(State.DUE, isha.state)
        assertEquals(isha.instance.id, view.current?.instance?.id)
        assertEquals(view.today.first().startClock, isha.endClock)

        val prayed = Event(1, now, Event.PRAYED, isha.instance.id)
        assertEquals(State.PRAYED, at(now, prayed).carryOver.single().state)
        assertEquals(State.DUE, at(now, prayed, Event(2, now, Event.UNDO, isha.instance.id)).carryOver.single().state)
        // Once Fajr opens, the carry-over leaves silently.
        assertEquals(
            emptyList(),
            at(
                view.today
                    .first()
                    .instance.start,
            ).carryOver,
        )
    }

    /** Waking after sleep shows one reminder for the open window and nothing for those that closed. */
    @Test
    fun wakingAfterSleepRemindsOnceForTheOpenWindowOnly() {
        val view = at(lahore(26, 16))
        val reminder = assertNotNull(view.reminder(emptySet()))
        assertEquals(Prayer.ASR, reminder.instance.prayer)
        assertNull(view.reminder(setOf(assertNotNull(reminder.dueId))))
        assertEquals(State.CLOSED_UNMARKED, view.today[1].state)
        // Between sunrise and Dhuhr no window is open, so there is nothing to remind of.
        assertNull(at(lahore(26, 9)).reminder(emptySet()))
    }

    @Test
    fun snoozeMovesTheReminderAndPrayedEndsIt() {
        val now = lahore(26, 13, 30)
        val dhuhr = assertNotNull(at(now).current)
        assertEquals(listOf(10, 30, 60), dhuhr.snoozeOptions)
        val first = assertNotNull(dhuhr.dueId)

        val until = now + 30 * MINUTE_MS
        val snooze = Event(1, now, Event.SNOOZE, dhuhr.instance.id, until)
        val snoozed = at(now + MINUTE_MS, snooze)
        assertEquals(State.SNOOZED, snoozed.current?.state)
        assertNull(snoozed.reminder(setOf(first)))
        assertEquals(until, snoozed.intents.first().at)
        assertEquals(SNOOZE, snoozed.intents.first().kind)
        assertEquals(until, snoozed.nextChangeAt)

        // When the snooze comes due it is a new reminder, even though the first one was delivered.
        val again = assertNotNull(at(until, snooze).reminder(setOf(first)))
        assertNotEquals(first, again.dueId)

        val prayed = at(until, snooze, Event(2, until, Event.PRAYED, dhuhr.instance.id))
        assertEquals(State.PRAYED, prayed.current?.state)
        assertNull(prayed.reminder(emptySet()))
        assertTrue(prayed.intents.none { it.instanceId == dhuhr.instance.id })
    }

    @Test
    fun intentsAreFutureSortedAndInsideTheirWindows() {
        val now = lahore(26, 13, 30)
        val view = assertNotNull(view(Settings("pk-lahore", "karachi", asrHanafi = true, offsetMin = 10), emptyList(), now))
        // Two days ahead: the rest of today, tomorrow and the day after.
        assertEquals(13, view.intents.size)
        assertEquals(view.intents.sortedWith(compareBy({ it.at }, { it.id })).map { it.id }, view.intents.map { it.id })
        assertTrue(view.intents.all { it.at > now && it.at < it.windowEnd })
        assertEquals(
            view.intents.size,
            view.intents
                .map { it.id }
                .toSet()
                .size,
        )
        assertEquals(assertNotNull(view.next).instance.start + 10 * MINUTE_MS, view.intents.first().at)
    }

    @Test
    fun unknownSettingsGiveNoView() {
        assertNull(view(Settings("xx-nowhere", "karachi", asrHanafi = true, offsetMin = 0), emptyList(), lahore(26, 13)))
        assertNull(view(Settings("pk-lahore", "unknown", asrHanafi = true, offsetMin = 0), emptyList(), lahore(26, 13)))
    }
}
