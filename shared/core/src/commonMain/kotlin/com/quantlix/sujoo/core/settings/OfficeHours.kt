package com.quantlix.sujoo.core.settings

import com.quantlix.sujoo.core.cities.clockLabel

/** Days of the week in the order of `Zone.localDay`/`weekday`: 0 = Sunday. */
val WEEKDAY_KEYS = listOf("sun", "mon", "tue", "wed", "thu", "fri", "sat")

/**
 * One block of the working day, in the active place's wall clock (`workHours`).
 * [fromMin] and [toMin] are minutes after local midnight, so 09:00 is 540 and the end of the day is 1440 (`24:00`).
 * A block whose [toMin] is at or before [fromMin] runs past midnight and belongs to the day it starts on.
 */
class WorkHours(
    val days: Set<Int>,
    val fromMin: Int,
    val toMin: Int,
) {
    val startsBeforeMidnight get() = toMin <= fromMin

    val label get() = "${daysLabel()} · ${clockLabel(fromMin)}–${clockLabel(toMin)}"

    fun daysLabel(): String =
        when (days) {
            setOf(1, 2, 3, 4, 5) -> {
                "Mon–Fri"
            }

            setOf(0, 1, 2, 3, 4, 5) -> {
                "Sun–Fri"
            }

            setOf(1, 2, 3, 4, 5, 6) -> {
                "Mon–Sat"
            }

            setOf(0, 1, 2, 3, 4, 5, 6) -> {
                "Every day"
            }

            else -> {
                days
                    .sorted()
                    .joinToString(", ") { WEEKDAY_KEYS[it].replaceFirstChar { c -> c.uppercase() } }
            }
        }

    /** True when [minuteOfDay] on [weekday] falls inside this block. [weekday] is 0 = Sunday. */
    fun covers(
        weekday: Int,
        minuteOfDay: Int,
    ): Boolean =
        if (startsBeforeMidnight) {
            (weekday in days && minuteOfDay >= fromMin) || ((weekday + 6) % 7 in days && minuteOfDay < toMin)
        } else {
            weekday in days && minuteOfDay >= fromMin && minuteOfDay < toMin
        }

    companion object {
        /** A sensible default for someone at a desk: Monday to Friday, 09:00 to 18:00. */
        val DEFAULT = WorkHours(setOf(1, 2, 3, 4, 5), 9 * 60, 18 * 60)
    }
}

/**
 * The office hours a user chooses, if any. When absent, reminders arrive for every prayer, all day, which is the engine's
 * behaviour with no configuration. When set, a first reminder that lands outside these hours is not due (a snooze still lets an
 * explicit snooze fire, and the UI says so).
 */
class OfficeHours(
    val blocks: List<WorkHours>,
) {
    val isEmpty get() = blocks.isEmpty()

    /** True when [instant] is inside any block, read in the active place's wall clock. */
    fun isOpenAt(
        weekday: Int,
        minuteOfDay: Int,
    ): Boolean = blocks.any { it.covers(weekday, minuteOfDay) }

    fun summary(): String =
        blocks
            .joinToString("; ") { it.label }
            .ifEmpty { "Every hour" }

    /** `mon,tue,wed,thu,fri|09:00|18:00`, blocks joined by `;`. Days are three-letter keys so a stored line stays readable. */
    fun encode(): String =
        blocks.joinToString(";") { block ->
            val days = block.days.sorted().joinToString(",") { WEEKDAY_KEYS[it] }
            "$days|${clockLabel(block.fromMin)}|${clockLabel(block.toMin)}"
        }

    companion object {
        val DEFAULT = OfficeHours(listOf(WorkHours.DEFAULT))

        /** Null for an empty value; an invalid block is skipped, because stored data is a trust boundary. */
        fun decode(value: String?): OfficeHours? {
            if (value.isNullOrBlank()) return null
            val blocks = value.split(';').mapNotNull(::parseBlock)
            return if (blocks.isEmpty()) null else OfficeHours(blocks)
        }

        private fun parseBlock(text: String): WorkHours? {
            val fields = text.split('|')
            if (fields.size != 3) return null
            val days = fields[0].split(',').mapNotNull { WEEKDAY_KEYS.indexOf(it).takeIf { index -> index >= 0 } }.toSet()
            val from = minutesOf(fields[1]) ?: return null
            val to = minutesOf(fields[2]) ?: return null
            return validate(days, from, to).getOrNull()
        }

        /** `HH:mm` or `24:00` as minutes after midnight. */
        fun minutesOf(clock: String): Int? {
            val parts = clock.split(':')
            if (parts.size != 2) return null
            val hour = parts[0].toIntOrNull() ?: return null
            val minute = parts[1].toIntOrNull() ?: return null
            if (minute !in 0..59) return null
            if (hour == 24 && minute == 0) return 1440
            if (hour !in 0..23) return null
            return hour * 60 + minute
        }

        /**
         * A block is valid when it names at least one day and has a length: `from` before `to`, or `to` before `from` for a block
         * that crosses midnight. `from == to` is neither, so it is rejected and cannot be saved.
         */
        fun validate(
            days: Set<Int>,
            fromMin: Int,
            toMin: Int,
        ): Result<WorkHours> {
            if (days.isEmpty()) return Result.failure(IllegalArgumentException("Pick at least one day."))
            if (days.any { it !in 0..6 }) return Result.failure(IllegalArgumentException("Pick a real day."))
            if (fromMin !in 0..1439) return Result.failure(IllegalArgumentException("Start between 00:00 and 23:59."))
            if (toMin !in 1..1440) return Result.failure(IllegalArgumentException("End between 00:01 and 24:00."))
            if (fromMin == toMin) return Result.failure(IllegalArgumentException("Start and end can't be the same."))
            return Result.success(WorkHours(days, fromMin, toMin))
        }
    }
}
