package com.quantlix.sujoo.core.events

import com.quantlix.sujoo.core.planner.dueId
import com.quantlix.sujoo.core.planner.fnv1a64
import com.quantlix.sujoo.core.planner.intentId
import com.quantlix.sujoo.core.planner.pending
import com.quantlix.sujoo.core.utc
import com.quantlix.sujoo.core.windows.Instance
import com.quantlix.sujoo.core.windows.Prayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/** The reminder state machine's transition table, on a Dhuhr open 12:00–15:42 with its reminder at 13:00. */
class FoldTest {
    private fun at(
        hour: Int,
        minute: Int = 0,
    ) = utc(2026, 11, 26, hour, minute)

    private val dhuhr = Instance("pk-lahore/2026-11-26/dhuhr", Prayer.DHUHR, at(12), at(15, 42), computable = true)
    private var seq = 0L

    private fun event(
        type: String,
        t: Long,
        until: Long = 0,
    ) = Event(++seq, t, type, dhuhr.id, until)

    private fun state(
        now: Long,
        vararg events: Event,
    ) = fold(dhuhr, events.toList(), offsetMin = 60, now).state

    @Test
    fun timeAloneMovesAnUnmarkedInstance() {
        assertEquals(State.UPCOMING, state(at(11, 59)))
        assertEquals(State.OPEN, state(at(12)))
        assertEquals(State.DUE, state(at(13)))
        assertEquals(State.CLOSED_UNMARKED, state(at(15, 42)))
    }

    @Test
    fun prayedAndUndo() {
        val prayed = event(Event.PRAYED, at(13, 10))
        assertEquals(State.PRAYED, state(at(14), prayed))
        assertEquals(State.CLOSED_PRAYED, state(at(15, 42), prayed))
        assertEquals(State.DUE, state(at(15), prayed, event(Event.UNDO, at(15))))
        // An undo at the closing instant is too late.
        assertEquals(State.CLOSED_PRAYED, state(at(16), prayed, event(Event.UNDO, at(15, 42))))
        // Marked early, then undone before the reminder: back to Open, not Due.
        assertEquals(State.OPEN, state(at(12, 30), event(Event.PRAYED, at(12, 10)), event(Event.UNDO, at(12, 20))))
        // A tap before the window opens changes nothing.
        assertEquals(State.DUE, state(at(13), event(Event.PRAYED, at(11))))
    }

    @Test
    fun snooze() {
        val snooze = event(Event.SNOOZE, at(13, 5), until = at(13, 35))
        assertEquals(State.SNOOZED, state(at(13, 20), snooze))
        assertEquals(State.DUE, state(at(13, 35), snooze))
        assertEquals(State.PRAYED, state(at(13, 20), snooze, event(Event.PRAYED, at(13, 10))))
        // Never to or past the window end and only from Due.
        assertEquals(State.DUE, state(at(15, 40), event(Event.SNOOZE, at(15, 35), until = at(15, 42))))
        assertEquals(State.OPEN, state(at(12, 40), event(Event.SNOOZE, at(12, 30), until = at(12, 50))))
        // Prayed cancels a pending snooze, and undo does not bring it back.
        assertEquals(State.DUE, state(at(13, 20), snooze, event(Event.PRAYED, at(13, 10)), event(Event.UNDO, at(13, 15))))
    }

    @Test
    fun clockJumpsAndDuplicatesCannotCorruptState() {
        val prayed = event(Event.PRAYED, at(13, 10))
        // The clock jumps back to before the tap, even to before the window: still prayed (daily-reset E6).
        assertEquals(State.PRAYED, state(at(13), prayed))
        assertEquals(State.PRAYED, state(at(11), prayed))
        // Events fold in device order whatever order they arrive in, and a repeated seq counts once.
        val undo = event(Event.UNDO, at(13, 20))
        assertEquals(State.DUE, state(at(14), undo, prayed, prayed))
    }

    @Test
    fun anUncomputableInstanceNeverBecomesDue() {
        val missing = Instance("gb-london/2026-06-21/fajr", Prayer.FAJR, 0, 0, computable = false)
        val status = fold(missing, emptyList(), offsetMin = 0, now = at(13))
        assertEquals(State.UNCOMPUTABLE, status.state)
        assertNull(pending(missing, status))
    }

    @Test
    fun pendingIntentsFollowTheState() {
        fun pendingAt(
            now: Long,
            vararg events: Event,
        ) = pending(dhuhr, fold(dhuhr, events.toList(), offsetMin = 60, now))

        assertEquals(at(13), pendingAt(at(11))?.at)
        assertEquals(at(13), pendingAt(at(12, 30))?.at)
        assertNull(pendingAt(at(13))) // consumed once due
        val snooze = event(Event.SNOOZE, at(13, 5), until = at(13, 35))
        assertEquals(at(13, 35), pendingAt(at(13, 20), snooze)?.at)
        assertNull(pendingAt(at(13, 20), snooze, event(Event.PRAYED, at(13, 10))))
        assertNull(pendingAt(at(16)))
        // A reminder offset that lands at or after the window end yields no reminder at all.
        assertNull(pending(dhuhr, fold(dhuhr, emptyList(), offsetMin = 222, now = at(11))))
    }

    @Test
    fun dueIdsAreStableAndDistinguishTheSnooze() {
        val first = dueId(dhuhr, fold(dhuhr, emptyList(), offsetMin = 60, now = at(13)))
        assertEquals(intentId(dhuhr.id, "first", at(13)), first)
        val snooze = event(Event.SNOOZE, at(13, 5), until = at(13, 35))
        assertNotEquals(first, dueId(dhuhr, fold(dhuhr, listOf(snooze), offsetMin = 60, now = at(13, 35))))
        assertNull(dueId(dhuhr, fold(dhuhr, emptyList(), offsetMin = 60, now = at(12, 30))))
        // Published FNV-1a 64 vectors pin the id algorithm.
        assertEquals("cbf29ce484222325", fnv1a64(""))
        assertEquals("af63dc4c8601ec8c", fnv1a64("a"))
        assertEquals("85944171f73967e8", fnv1a64("foobar"))
    }

    @Test
    fun storedLinesRoundTripAndGarbageIsRejected() {
        val line = Event(7, at(13, 5), Event.SNOOZE, dhuhr.id, at(13, 35)).encode()
        assertEquals(line, Event.parse(line)?.encode())
        for (bad in listOf(
            "",
            "1|2|prayed",
            "x|2|prayed|a/b/c|0",
            "1|2|missed|a/b/c|0",
            "1|2|prayed|a/b/c|soon",
        )) {
            assertNull(Event.parse(bad), bad)
        }
    }
}
