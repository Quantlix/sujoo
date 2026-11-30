package com.quantlix.sujoo.core.events

import com.quantlix.sujoo.core.cities.MINUTE_MS
import com.quantlix.sujoo.core.windows.Instance

/**
 * One user action. Only these are stored, append-only, one per line as `seq|t|type|instanceId|until`.
 * [seq] is the device's own counter, so the fold survives a clock that jumps backward.
 */
class Event(
    val seq: Long,
    val t: Long,
    val type: String,
    val instanceId: String,
    val until: Long = 0,
) {
    fun encode() = "$seq|$t|$type|$instanceId|$until"

    companion object {
        const val PRAYED = "prayed"
        const val UNDO = "undo"
        const val SNOOZE = "snooze"

        /** Null for a line that isn't an event: stored data is a trust boundary. */
        fun parse(line: String): Event? {
            val fields = line.split('|')
            if (fields.size != 5 || fields[2] !in setOf(PRAYED, UNDO, SNOOZE)) return null
            return Event(
                seq = fields[0].toLongOrNull() ?: return null,
                t = fields[1].toLongOrNull() ?: return null,
                type = fields[2],
                instanceId = fields[3],
                until = fields[4].toLongOrNull() ?: return null,
            )
        }
    }
}

/** There is deliberately no "missed" state: a window that ends unmarked is only [CLOSED_UNMARKED]. */
enum class State {
    UPCOMING,
    OPEN,
    DUE,
    SNOOZED,
    PRAYED,
    CLOSED_PRAYED,
    CLOSED_UNMARKED,
    UNCOMPUTABLE,
}

/** [reminderAt] and [snoozeUntil] are 0 when there is none. */
class Status(
    val state: State,
    val reminderAt: Long = 0,
    val snoozeUntil: Long = 0,
)

/**
 * `state = fold(events, schedule, now)`: the reminder state machine's transition table. Nothing time-driven is
 * ever stored, so a closed app, a sleeping laptop or a suspended service worker can't corrupt it. [events] are this instance's.
 *
 * [openAt] is the office-hours guard: a first reminder whose instant falls outside the user's office hours is not due, so the
 * instance stays [State.OPEN] for that day and no intent is planned for it. A snooze ignores it.
 */
fun fold(
    instance: Instance,
    events: List<Event>,
    offsetMin: Int,
    now: Long,
    openAt: (Long) -> Boolean = { true },
): Status {
    if (!instance.computable) return Status(State.UNCOMPUTABLE)
    val due = instance.start + offsetMin * MINUTE_MS
    val reminderAt = due.takeIf { it < instance.end && openAt(it) } ?: 0
    var prayed = false
    var snoozeUntil = 0L
    for (event in events.distinctBy { it.seq }.sortedBy { it.seq }) {
        if (event.t >= instance.end) continue // guards use the event's own time
        when (event.type) {
            Event.PRAYED -> {
                if (!prayed && event.t >= instance.start) {
                    prayed = true
                    snoozeUntil = 0
                }
            }

            // Undo never brings a snooze back
            Event.UNDO -> {
                prayed = false
            }

            // Only from Due, and never to or past the window end
            Event.SNOOZE -> {
                if (!prayed && reminderAt != 0L && event.t >= maxOf(reminderAt, snoozeUntil) && event.until in event.t + 1..<instance.end) {
                    snoozeUntil = event.until
                }
            }
        }
    }
    val state =
        when {
            now >= instance.end -> if (prayed) State.CLOSED_PRAYED else State.CLOSED_UNMARKED

            prayed -> State.PRAYED

            now < instance.start -> State.UPCOMING

            // Open until the reminder is reached
            reminderAt == 0L || now < reminderAt -> State.OPEN

            now < snoozeUntil -> State.SNOOZED

            else -> State.DUE
        }
    return Status(state, reminderAt, snoozeUntil)
}
