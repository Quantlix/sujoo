package com.quantlix.sujoo.client

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.quantlix.sujoo.core.Row
import com.quantlix.sujoo.core.Settings
import com.quantlix.sujoo.core.View
import com.quantlix.sujoo.core.cities.CustomPlace
import com.quantlix.sujoo.core.cities.MINUTE_MS
import com.quantlix.sujoo.core.cities.cityById
import com.quantlix.sujoo.core.events.Event
import com.quantlix.sujoo.core.settings.OfficeHours
import com.quantlix.sujoo.core.snooze.resolveSnooze
import com.quantlix.sujoo.core.times.methodById
import com.quantlix.sujoo.core.view
import com.quantlix.sujoo.core.windows.Prayer

/**
 * Where a host keeps the user's data. It stays on the device: nothing here needs an account or a network.
 * shortcut: a key-value port a host backs with files; replace with the Room database in the full Android app.
 */
interface Store {
    fun get(key: String): String?

    fun put(
        key: String,
        value: String,
    )

    /** The append-only event log, one line per event. */
    fun events(): List<String>

    fun append(event: String)
}

/** shortcut: English only; move the names to the translated copy when it lands. */
val Prayer.label get() = key.replaceFirstChar { it.uppercase() }

/**
 * The one entry point every trigger calls: fold the stored events, ask the core, and show at most one reminder.
 * [tick] is idempotent, so a host calls it on a timer, after sleep and after every user action alike.
 */
class Reminders(
    private val store: Store,
    private val clock: () -> Long,
    /** Shows one notification and answers whether it could. A reminder that could not be shown is tried again on the next tick. */
    private val notify: (title: String, body: String) -> Boolean,
) {
    private val events = store.events().mapNotNull(Event::parse).toMutableList()
    private var delivered =
        store
            .get(DELIVERED)
            .orEmpty()
            .split(',')
            .filter { it.isNotEmpty() }
    private var lastTapAt = 0L

    /** Null until a city and a method are chosen. */
    var settings: Settings? by mutableStateOf(loadSettings())
        private set

    /** Computed straight away, so a returning user never sees the first-run screen flash before the first tick. */
    var view: View? by mutableStateOf(settings?.let { view(it, events, clock()) })
        private set
    var now: Long by mutableStateOf(clock())
        private set

    /** When the test reminder is due, or 0. */
    var testAt: Long by mutableStateOf(0L)
        private set

    /** Recomputes everything from the wall clock and returns the next instant at which anything changes. */
    fun tick(): Long {
        val now = clock()
        val view = settings?.let { view(it, events, now) }
        this.now = now
        this.view = view
        view?.reminder(delivered)?.let { row ->
            val name = row.instance.prayer.label
            // Recorded only once it is shown: a crash or a missing tray icon repeats a reminder instead of losing one.
            if (notify(if (now - row.instance.start < 2 * MINUTE_MS) "$name has begun" else "$name is open", "Until ${row.endClock}")) {
                delivered = (delivered + listOfNotNull(row.dueId)).takeLast(50)
                store.put(DELIVERED, delivered.joinToString(","))
            }
        }
        if (testAt in 1..now && notify("Sujoo test reminder", "Reminders arrive like this on this computer.")) testAt = 0
        return listOfNotNull(view?.nextChangeAt, testAt.takeIf { it > now }).minOrNull() ?: Long.MAX_VALUE
    }

    fun save(settings: Settings) {
        val asr = if (settings.asrHanafi) HANAFI else "standard"
        store.put(SETTINGS, listOf(settings.cityId, settings.methodId, asr, settings.offsetMin).joinToString("|"))
        // Office hours and a typed-in place live under their own keys, so the four-field settings line stays readable and older
        // builds ignore what they don't know instead of failing to parse it.
        val hours = settings.officeHours
        store.put(OFFICE_HOURS, if (hours == null || hours.isEmpty) "" else hours.encode())
        val place = settings.customPlace
        store.put(PLACE, if (place == null || cityById(settings.cityId) != null) "" else place.encode())
        this.settings = settings
        tick()
    }

    fun prayed(row: Row) = append(Event.PRAYED, row)

    fun undo(row: Row) = append(Event.UNDO, row)

    /** The tap is checked again now, so a stale button snoozes for less or not at all, never past the window end. */
    fun snooze(
        row: Row,
        minutes: Int,
    ) {
        val now = clock()
        val valid = resolveSnooze(now, minutes, row.instance.end)
        if (valid == null) tick() else append(Event.SNOOZE, row, now + valid * MINUTE_MS)
    }

    fun testReminder() {
        testAt = clock() + MINUTE_MS
    }

    private fun append(
        type: String,
        row: Row,
        until: Long = 0,
    ) {
        val now = clock()
        // One physical tap is one event: taps within 300 ms are debounced.
        if (now - lastTapAt in 0..<300) return
        lastTapAt = now
        val event = Event((events.maxOfOrNull { it.seq } ?: 0) + 1, now, type, row.instance.id, until)
        // Stored before it is applied, so a tap is never lost.
        store.append(event.encode())
        events += event
        tick()
    }

    private fun loadSettings(): Settings? {
        val fields = store.get(SETTINGS)?.split('|') ?: return null
        if (fields.size != 4 || methodById(fields[1]) == null) return null
        val custom = CustomPlace.decode(store.get(PLACE))
        // A bundled city wins; otherwise the typed-in place must be the one the settings name, or the settings are unusable.
        if (cityById(fields[0]) == null && custom?.id != fields[0]) return null
        return Settings(
            cityId = fields[0],
            methodId = fields[1],
            asrHanafi = fields[2] == HANAFI,
            offsetMin = fields[3].toIntOrNull() ?: 0,
            officeHours = OfficeHours.decode(store.get(OFFICE_HOURS)),
            customPlace = custom?.takeIf { cityById(fields[0]) == null },
        )
    }

    private companion object {
        const val SETTINGS = "settings"
        const val OFFICE_HOURS = "officeHours"
        const val PLACE = "place"
        const val DELIVERED = "delivered"
        const val HANAFI = "hanafi"
    }
}
