package com.quantlix.sujoo.core.planner

import com.quantlix.sujoo.core.events.State
import com.quantlix.sujoo.core.events.Status
import com.quantlix.sujoo.core.windows.Instance

const val FIRST = "first"
const val SNOOZE = "snooze"

/** A reminder the shell should have scheduled. The shell only reconciles its OS queue to these. */
class Intent(
    val id: String,
    val kind: String,
    val at: Long,
    val instanceId: String,
    val windowEnd: Long,
)

internal fun fnv1a64(text: String): String {
    var hash = 0xcbf29ce484222325uL
    for (byte in text.encodeToByteArray()) hash = (hash xor (byte.toULong() and 0xffuL)) * 0x100000001b3uL
    return hash.toString(16).padStart(16, '0')
}

/** FNV-1a 64 over `v1|cityId|civilDate|prayer|kind|atMillis`, as 16 hex characters. */
fun intentId(
    instanceId: String,
    kind: String,
    at: Long,
): String = fnv1a64("v1|${instanceId.replace('/', '|')}|$kind|$at")

/** The reminder an instance is still waiting for, if any. Never at or after its window end, and none once it is prayed or closed. */
fun pending(
    instance: Instance,
    status: Status,
): Intent? {
    val (kind, at) =
        when (status.state) {
            State.UPCOMING, State.OPEN -> FIRST to status.reminderAt
            State.SNOOZED -> SNOOZE to status.snoozeUntil
            else -> return null
        }
    return if (at == 0L) null else Intent(intentId(instance.id, kind, at), kind, at, instance.id, instance.end)
}

/** The id of the latest intent a Due instance has passed. A delivery log of these ids keeps a reminder from being shown twice. */
fun dueId(
    instance: Instance,
    status: Status,
): String? =
    when {
        status.state != State.DUE -> null
        status.snoozeUntil != 0L -> intentId(instance.id, SNOOZE, status.snoozeUntil)
        else -> intentId(instance.id, FIRST, status.reminderAt)
    }
