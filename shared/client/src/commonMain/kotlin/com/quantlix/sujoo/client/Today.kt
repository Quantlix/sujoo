package com.quantlix.sujoo.client

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quantlix.sujoo.core.Settings
import com.quantlix.sujoo.core.View
import com.quantlix.sujoo.core.cities.CITIES
import com.quantlix.sujoo.core.cities.MINUTE_MS
import com.quantlix.sujoo.core.cities.cityById
import com.quantlix.sujoo.core.cities.nearestCities
import com.quantlix.sujoo.core.events.State
import com.quantlix.sujoo.core.times.METHODS
import com.quantlix.sujoo.core.times.methodById
import com.quantlix.sujoo.core.times.suggestMethod
import com.quantlix.sujoo.core.windows.Prayer
import com.quantlix.sujoo.core.Row as PrayerRow

private val DAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private val CARD = RoundedCornerShape(10.dp)

/** "Fri 27 Nov", read from the city's civil date, so the device's zone is never consulted. */
private fun dateLabel(view: View) =
    "${DAYS[view.weekday]} ${view.civilDate.substring(8).toInt()} ${MONTHS[view.civilDate.substring(5, 7).toInt() - 1]}"

/** "1 h 12 min", rounded up to the minute. */
fun countdown(ms: Long): String {
    val minutes = ((ms + MINUTE_MS - 1) / MINUTE_MS).coerceAtLeast(1)
    return listOfNotNull("${minutes / 60} h".takeIf { minutes >= 60 }, "${minutes % 60} min".takeIf { minutes % 60 > 0 }).joinToString(" ")
}

/** Sujoo's screens, shared by every Compose host. A host adds its own settings rows through [hostSettings]. */
@Composable
fun SujooApp(
    reminders: Reminders,
    dark: Boolean = isSystemInDarkTheme(),
    hostSettings: @Composable () -> Unit = {},
) {
    var settingsOpen by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalPalette provides if (dark) Dark else Light) {
        Box(Modifier.fillMaxSize().background(LocalPalette.current.bg), contentAlignment = Alignment.TopCenter) {
            // One readable column, however wide the window is dragged.
            Box(Modifier.widthIn(max = 520.dp)) {
                val view = reminders.view
                if (view == null || settingsOpen) {
                    SettingsScreen(reminders, hostSettings) { settingsOpen = false }
                } else {
                    TodayScreen(view, reminders) { settingsOpen = true }
                }
            }
        }
    }
}

@Composable
private fun TodayScreen(
    view: View,
    reminders: Reminders,
    onSettings: () -> Unit,
) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 24.dp)) {
            Txt("${view.city.name} · ${dateLabel(view)}", 13.sp, palette.ink2, FontWeight.Medium)
            Spacer(Modifier.height(12.dp))
            ReminderCard(view, reminders)
        }
        Rule()
        for (row in view.carryOver) {
            Line(row, view, lastNight = true)
            Rule()
        }
        for (row in view.today) {
            Line(row, view)
            Rule()
            // Sunrise ends Fajr. It is on the list as information, in secondary ink, because it is not a prayer.
            if (row.instance.prayer == Prayer.FAJR && row.instance.computable) {
                Line("Sunrise", "Not a prayer", palette.ink2, row.endClock, muted = true)
                Rule()
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Txt(view.method.name, 12.sp, palette.ink2)
                Txt(if (reminders.settings?.asrHanafi == true) "Hanafi Asr" else "Standard Asr", 12.sp, palette.ink2)
                // Say why a prayer passed without a reminder, rather than leaving a silent gap (the engine never says "missed").
                view.officeHours?.let { Txt("Reminders ${it.summary()}", 12.sp, palette.ink2) }
            }
            Pill("Settings", onClick = onSettings)
        }
    }
}

/** The reminder card: its title and "until" line follow the open window, and every action on a prayer lives here. */
@Composable
private fun ReminderCard(
    view: View,
    reminders: Reminders,
) {
    val palette = LocalPalette.current
    val row = view.current
    if (row == null) {
        // Between windows the card names the next prayer and its actions rest.
        val next = view.next
        Txt(next?.instance?.prayer?.label ?: "No prayer times", 34.sp, weight = FontWeight.SemiBold)
        val line = next?.let { "Begins at ${it.startClock} · in ${countdown(it.instance.start - reminders.now)}" }
        Txt(line ?: "They can't be calculated for this place today.", 14.sp, palette.ink2)
        return
    }
    val name = row.instance.prayer.label
    Txt(if (row in view.carryOver) "$name · last night" else name, 34.sp, weight = FontWeight.SemiBold)
    Txt("Open until ${row.endClock} · ${countdown(row.instance.end - reminders.now)} left", 14.sp, palette.accentInk, FontWeight.SemiBold)
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (row.state == State.PRAYED) {
            // Status is caption text with a mark, never a pill. Undo stays here until the window ends, with no time limit.
            Txt("✓ Prayed", 14.sp, palette.success, FontWeight.SemiBold, Modifier.padding(end = 4.dp))
            Pill("Undo", description = "Undo prayed for $name") { reminders.undo(row) }
        } else {
            Pill("Prayed", primary = true, description = "Mark $name as prayed") { reminders.prayed(row) }
            for (minutes in row.snoozeOptions) {
                Pill(if (minutes < 60) "$minutes min" else "1 h", description = "Remind me about $name in $minutes minutes") {
                    reminders.snooze(row, minutes)
                }
            }
        }
    }
    val note =
        when {
            row.state == State.SNOOZED -> "Reminding you at ${view.city.zone.clock(row.status.snoozeUntil)}"
            row.state == State.DUE && row.snoozeOptions.isEmpty() -> "Only a few minutes left in this window."
            else -> return
        }
    Spacer(Modifier.height(10.dp))
    Txt(note, 13.sp, palette.ink2)
}

@Composable
private fun Line(
    row: PrayerRow,
    view: View,
    lastNight: Boolean = false,
) {
    val palette = LocalPalette.current
    val current = row === view.current
    val (caption, captionColor) =
        when {
            !row.instance.computable -> "Can't be calculated at this latitude today" to palette.ink2

            row.state == State.PRAYED || row.state == State.CLOSED_PRAYED -> "✓ Prayed" to palette.success

            current -> "Open until ${row.endClock}" to palette.accentInk

            // A window that ended unmarked says nothing at all.
            else -> null to palette.ink2
        }
    val name = row.instance.prayer.label + if (lastNight) " · last night" else ""
    Line(name, caption, captionColor, row.startClock.ifEmpty { "—" }, current)
}

/** A prayer timeline row: the name with its state as a caption, and the time at the far end. Rows are ruled, never boxed. */
@Composable
private fun Line(
    name: String,
    caption: String?,
    captionColor: Color,
    time: String,
    current: Boolean = false,
    muted: Boolean = false,
) {
    val palette = LocalPalette.current
    val ink = if (muted) palette.ink2 else palette.ink
    val weight = if (muted) FontWeight.Medium else FontWeight.SemiBold
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        // The open window's one emphasis: a 2px index bar on the reading-start edge.
        Box(Modifier.width(2.dp).fillMaxHeight().background(if (current) palette.glow else Color.Transparent))
        Column(Modifier.weight(1f).padding(start = 22.dp, top = 10.dp, bottom = 10.dp)) {
            Txt(name, 15.sp, ink, weight)
            if (caption != null) Txt(caption, 12.sp, captionColor, if (current) FontWeight.SemiBold else FontWeight.Medium)
        }
        Txt(time, 19.sp, ink, weight, Modifier.padding(end = 24.dp))
    }
}

@Composable
private fun SettingsScreen(
    reminders: Reminders,
    hostSettings: @Composable () -> Unit,
    onDone: () -> Unit,
) {
    val palette = LocalPalette.current
    val saved = reminders.settings
    var cityId by remember { mutableStateOf(saved?.cityId) }
    var custom by remember { mutableStateOf(saved?.customPlace) }
    var mode by remember { mutableStateOf(if (saved?.customPlace != null) PlaceMode.Coordinates else PlaceMode.City) }
    var methodId by remember { mutableStateOf(saved?.methodId) }
    var hanafi by remember { mutableStateOf(saved?.asrHanafi ?: false) }
    var offset by remember { mutableStateOf(saved?.offsetMin ?: 0) }
    var hours by remember { mutableStateOf(saved?.officeHours) }
    var suggested by remember { mutableStateOf(false) }
    val city = if (mode == PlaceMode.Coordinates) custom?.toCity() else cityId?.let(::cityById)
    val method = methodId?.let(::methodById)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(if (saved == null) "Where are you?" else "Settings", 24.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Pill("Done", primary = true, enabled = city != null && method != null) {
                if (city != null && method != null) {
                    reminders.save(
                        Settings(
                            cityId = city.id,
                            methodId = method.id,
                            asrHanafi = hanafi,
                            offsetMin = offset,
                            officeHours = hours,
                            customPlace = if (mode == PlaceMode.Coordinates) custom else null,
                        ),
                    )
                }
                onDone()
            }
        }
        PlaceSection(
            mode = mode,
            cityId = cityId,
            custom = custom,
            onMode = { mode = it },
            onCity = { id ->
                cityId = id
                custom = null
                // A first-run suggestion only: it never replaces a method the user already chose.
                val suggestion = suggestMethod(cityById(id)?.country.orEmpty())
                if (methodId == null && suggestion != null) {
                    methodId = suggestion.methodId
                    hanafi = suggestion.asrHanafi
                    suggested = true
                }
            },
            onCustom = { place ->
                custom = place
                cityId = place.id
                if (methodId == null) {
                    val suggestion =
                        suggestMethod(
                            nearestCities(place.lat, place.lon, 1)
                                .firstOrNull()
                                ?.first
                                ?.country
                                .orEmpty(),
                        )
                    if (suggestion != null) {
                        methodId = suggestion.methodId
                        hanafi = suggestion.asrHanafi
                        suggested = true
                    }
                }
            },
        )
        // First run asks one thing at a time: the place, then how its times are reckoned.
        if (city == null) return@Column
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Picker("Calculation method", method?.name, METHODS.map { it.id to it.name }) {
                methodId = it
                suggested = false
            }
            val lead =
                if (suggested) {
                    "Suggested for ${city.countryName.ifEmpty {
                        city.name
                    }}. "
                } else {
                    "Use the one your mosque or community follows. "
                }
            Txt(lead + "No method is the correct one, and you can change it at any time.", 12.sp, palette.ink2)
        }
        Choice("Asr", listOf(false to "Standard (Shafi'i, Maliki, Hanbali)", true to "Hanafi"), hanafi) { hanafi = it }
        Choice("Remind me", listOf(0 to "When it begins", 5 to "5 min after", 10 to "10 min after", 15 to "15 min after"), offset) {
            offset = it
        }
        OfficeHoursSection(hours) { hours = it }
        if (saved != null) {
            val waiting = reminders.testAt > 0
            val caption = if (waiting) "On its way. It arrives within a minute." else "Sends one in a minute, to show how reminders arrive."
            SettingRow("Test reminder", caption) { Pill("Send", enabled = !waiting) { reminders.testReminder() } }
        }
        hostSettings()
    }
}

/** One choice from a list: collapsed to the chosen value, opened into ruled rows with a search box when the list is long. */
@Composable
internal fun Picker(
    title: String,
    selected: String?,
    options: List<Pair<String, String>>,
    onPick: (String) -> Unit,
) {
    val palette = LocalPalette.current
    // Open until something is chosen, including by a suggestion.
    var open by remember(selected == null) { mutableStateOf(selected == null) }
    var query by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Txt(title, 12.sp, palette.ink2, FontWeight.SemiBold)
        if (!open) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(selected.orEmpty(), 15.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(end = 12.dp))
                Pill("Change", description = "Change $title") { open = true }
            }
            return@Column
        }
        if (options.size > 20) {
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = palette.ink, fontSize = 15.sp),
                cursorBrush = SolidColor(palette.ink),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(palette.surface)
                        .border(1.dp, palette.line, CircleShape)
                        .padding(horizontal = 16.dp),
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Txt("Search", 15.sp, palette.ink2)
                        field()
                    }
                },
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(
                    max = 236.dp,
                ).clip(CARD)
                .background(palette.surface)
                .border(1.dp, palette.line, CARD)
                .verticalScroll(rememberScrollState()),
        ) {
            val matches = options.filter { query.isBlank() || it.second.contains(query.trim(), ignoreCase = true) }
            if (matches.isEmpty()) {
                Txt(
                    "No match. Choose the nearest city on the list.",
                    13.sp,
                    palette.ink2,
                    modifier = Modifier.padding(14.dp),
                )
            }
            for ((index, option) in matches.withIndex()) {
                if (index > 0) Rule()
                val interaction = remember(option.first) { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                Txt(
                    option.second,
                    15.sp,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(if (hovered) palette.ink.copy(alpha = 0.06f) else Color.Transparent)
                            .clickable(interaction, indication = null, role = Role.Button) {
                                onPick(option.first)
                                open = false
                                query = ""
                            }.padding(horizontal = 14.dp, vertical = 11.dp),
                )
            }
        }
    }
}

/** A small set of options as chips. The chosen one carries a 2px ink border. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> Choice(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onPick: (T) -> Unit,
) {
    val palette = LocalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Txt(title, 12.sp, palette.ink2, FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((value, label) in options) {
                val chosen = value == selected
                Box(
                    Modifier
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(palette.surface)
                        .border(if (chosen) 2.dp else 1.dp, if (chosen) palette.ink else palette.line, CircleShape)
                        .selectable(chosen, role = Role.RadioButton) { onPick(value) }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) { Txt(label, 13.sp, weight = FontWeight.SemiBold) }
            }
        }
    }
}

/** A settings row: what it is, one line about it, and its control at the far end. */
@Composable
fun SettingRow(
    title: String,
    caption: String,
    control: @Composable () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Txt(title, 15.sp, weight = FontWeight.SemiBold)
            Txt(caption, 12.sp, LocalPalette.current.ink2)
        }
        control()
    }
}

/** An on/off switch. */
@Composable
fun Toggle(
    checked: Boolean,
    description: String,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    val palette = LocalPalette.current
    Box(
        Modifier
            .size(44.dp, 26.dp)
            .clip(CircleShape)
            .background(if (checked && enabled) palette.accent else palette.ink.copy(alpha = if (enabled) 0.22f else 0.08f))
            .semantics { contentDescription = description }
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.size(20.dp).clip(CircleShape).background(if (checked && enabled) palette.onAccent else palette.surface)) }
}
