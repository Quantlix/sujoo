package com.quantlix.sujoo.core.snooze

import com.quantlix.sujoo.core.cities.MINUTE_MS

val SNOOZE_MINUTES = listOf(10, 30, 60)

/** A duration is offered only if it ends strictly before the window does. With exactly 10:00 left, nothing is offered. */
fun snoozeOptions(
    now: Long,
    windowEnd: Long,
): List<Int> = SNOOZE_MINUTES.filter { now + it * MINUTE_MS < windowEnd }

/** Checked again at tap time: the largest still-valid duration up to the one tapped, or null when none is left. */
fun resolveSnooze(
    now: Long,
    requestedMin: Int,
    windowEnd: Long,
): Int? = snoozeOptions(now, windowEnd).lastOrNull { it <= requestedMin }
