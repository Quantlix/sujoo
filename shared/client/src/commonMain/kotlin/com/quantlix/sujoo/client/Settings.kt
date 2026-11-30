package com.quantlix.sujoo.client

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quantlix.sujoo.core.cities.CITIES
import com.quantlix.sujoo.core.cities.CustomPlace
import com.quantlix.sujoo.core.cities.ZONES
import com.quantlix.sujoo.core.cities.cityById
import com.quantlix.sujoo.core.cities.nearestCities
import com.quantlix.sujoo.core.cities.zoneById
import com.quantlix.sujoo.core.settings.OfficeHours
import com.quantlix.sujoo.core.settings.WorkHours
import kotlin.math.roundToInt

/** Which way the user is naming their place: a bundled city, or exact coordinates they typed in. */
internal enum class PlaceMode { City, Coordinates }

private val FIELD = RoundedCornerShape(10.dp)
private val SHORT_DAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

/**
 * The place: a searchable list of bundled cities, or exact latitude, longitude and time zone for anywhere else.
 * A typed-in place is validated before it is accepted, so an invalid one never reaches the core.
 */
@Composable
internal fun PlaceSection(
    mode: PlaceMode,
    cityId: String?,
    custom: CustomPlace?,
    onMode: (PlaceMode) -> Unit,
    onCity: (String) -> Unit,
    onCustom: (CustomPlace) -> Unit,
) {
    val palette = LocalPalette.current
    val city = cityId?.let(::cityById)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Txt("Place", 12.sp, palette.ink2, FontWeight.SemiBold)
        Choice(
            "How to set it",
            listOf(PlaceMode.City to "City list", PlaceMode.Coordinates to "Exact coordinates"),
            mode,
        ) { onMode(it) }

        if (mode == PlaceMode.City) {
            Picker(
                "City",
                city?.let { "${it.name}, ${it.countryName}" },
                CITIES.map { it.id to "${it.name}, ${it.countryName}" },
            ) { onCity(it) }
            Txt(
                "${CITIES.size} cities across ${CITIES.map { it.country }.toSet().size} countries. Not on the list? Use exact coordinates.",
                12.sp,
                palette.ink2,
            )
        } else {
            CoordinatesForm(custom, city?.name, onCustom)
        }
    }
}

/**
 * The exact-place form. The time zone is a choice from the bundled zones, never the device's; a hint offers the nearest
 * bundled city's zone, so most people only have to confirm the proposal.
 */
@Composable
private fun CoordinatesForm(
    custom: CustomPlace?,
    previousCity: String?,
    onCustom: (CustomPlace) -> Unit,
) {
    val palette = LocalPalette.current
    var name by remember { mutableStateOf(custom?.name ?: previousCity.orEmpty()) }
    var latText by remember { mutableStateOf(custom?.lat?.toString() ?: "") }
    var lonText by remember { mutableStateOf(custom?.lon?.toString() ?: "") }
    var zoneId by remember { mutableStateOf(custom?.zoneId) }

    val lat = latText.trim().toDoubleOrNull()
    val lon = lonText.trim().toDoubleOrNull()
    val nearest = if (lat != null && lon != null) nearestCities(lat, lon, limit = 1).firstOrNull() else null
    val result =
        if (lat != null && lon != null && zoneId != null) {
            CustomPlace.validate(name, lat, lon, zoneId!!)
        } else {
            null
        }
    val problem =
        when {
            name.isBlank() -> "Give this place a name."
            lat == null && latText.isNotBlank() -> "Latitude must be a number, for example 31.5204."
            lon == null && lonText.isNotBlank() -> "Longitude must be a number, for example 74.3587."
            lat == null || lon == null -> "Enter both latitude and longitude."
            zoneId == null -> "Choose the time zone this place keeps."
            result?.isFailure == true -> result.exceptionOrNull()?.message.orEmpty()
            else -> null
        }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextField("Name", name, "For example, my office or my village") { name = it }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) { TextField("Latitude", latText, "31.5204", modifier = Modifier) { latText = it } }
            Box(Modifier.weight(1f)) { TextField("Longitude", lonText, "74.3587", modifier = Modifier) { lonText = it } }
        }
        Picker("Time zone", zoneId?.let { zoneById(it)?.id }, ZONES.map { it.id to it.id }) { zoneId = it }
        if (nearest != null && zoneId == null) {
            val (near, km) = nearest
            Txt("Nearest city: ${near.name}, ${near.countryName} (${km.roundToInt()} km).", 12.sp, palette.ink2)
            Pill("Use ${near.zone.id}") { zoneId = near.zone.id }
        }
        if (problem != null) {
            Txt(problem, 12.sp, palette.ink2)
        } else if (result != null) {
            Pill("Use this place", primary = true) { result.getOrNull()?.let(onCustom) }
        }
    }
}

/**
 * Office hours (`workHours`): the hours a reminder may arrive in. Off means every prayer, all day, which is what the
 * engine does with no configuration. Each block is a set of days and a start and end, so a Friday half-day is two blocks.
 */
@Composable
internal fun OfficeHoursSection(
    hours: OfficeHours?,
    onChange: (OfficeHours?) -> Unit,
) {
    val palette = LocalPalette.current
    var editing by remember { mutableStateOf<Int?>(null) }
    val blocks = hours?.blocks.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Txt("Office hours", 12.sp, palette.ink2, FontWeight.SemiBold)
        Choice(
            "Reminders arrive",
            listOf(false to "Any time", true to "Only in office hours"),
            hours != null,
        ) { only -> onChange(if (only) OfficeHours(listOf(WorkHours.DEFAULT)) else null) }
        if (hours == null) {
            Txt("Every prayer reminds you, whatever the hour. Turn this on to keep reminders to your working day.", 12.sp, palette.ink2)
            return@Column
        }
        Txt("A reminder whose time falls outside these hours is skipped. A snooze you ask for still arrives.", 12.sp, palette.ink2)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(FIELD)
                .background(palette.surface)
                .border(1.dp, palette.line, FIELD),
        ) {
            for ((index, block) in blocks.withIndex()) {
                if (index > 0) Rule()
                BlockRow(
                    block,
                    onEdit = { editing = index },
                    onRemove =
                        {
                            val next = blocks.filterIndexed { i, _ -> i != index }
                            if (next.isEmpty()) onChange(null) else onChange(OfficeHours(next))
                        },
                )
            }
        }
        val edit = editing?.takeIf { it in blocks.indices }
        if (edit != null) {
            BlockEditor(
                block = blocks[edit],
                onCancel = { editing = null },
                onSave = { changed ->
                    onChange(OfficeHours(blocks.toMutableList().also { it[edit] = changed }))
                    editing = null
                },
            )
        } else {
            Pill("Add hours") { onChange(OfficeHours(blocks + WorkHours.DEFAULT)) }
        }
    }
}

@Composable
private fun BlockRow(
    block: WorkHours,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(block.label, 14.sp, weight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Pill("Edit", description = "Edit ${block.daysLabel()} hours") { onEdit() }
        Box(Modifier.padding(start = 8.dp)) { Pill("Remove", description = "Remove ${block.daysLabel()} hours") { onRemove() } }
    }
}

/** The block editor: day chips, a start and an end. Invalid input explains itself and cannot be saved. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockEditor(
    block: WorkHours,
    onCancel: () -> Unit,
    onSave: (WorkHours) -> Unit,
) {
    val palette = LocalPalette.current
    var days by remember(block) { mutableStateOf(block.days) }
    var fromText by remember(block) { mutableStateOf(clockText(block.fromMin)) }
    var toText by remember(block) { mutableStateOf(clockText(block.toMin)) }
    val from = OfficeHours.minutesOf(fromText)
    val to = OfficeHours.minutesOf(toText)
    val valid = if (from != null && to != null) OfficeHours.validate(days, from, to) else null
    val problem =
        when {
            days.isEmpty() -> "Pick at least one day."
            from == null -> "Start time is HH:mm, for example 09:00."
            to == null -> "End time is HH:mm, for example 18:00."
            valid?.isFailure == true -> valid.exceptionOrNull()?.message.orEmpty()
            to != null && from != null && to < from -> "This block runs past midnight, which is allowed."
            else -> null
        }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(FIELD)
            .background(palette.surface)
            .border(1.dp, palette.line, FIELD)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Txt("Days", 12.sp, palette.ink2, FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((index, label) in SHORT_DAYS.withIndex()) {
                val chosen = index in days
                Box(
                    Modifier
                        .height(32.dp)
                        .clip(CircleShape)
                        .background(if (chosen) palette.ink.copy(alpha = 0.10f) else palette.surface)
                        .border(if (chosen) 2.dp else 1.dp, if (chosen) palette.ink else palette.line, CircleShape)
                        .toggleable(chosen, role = Role.Checkbox) { on -> days = if (on) days + index else days - index }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Txt(label, 13.sp, weight = FontWeight.SemiBold) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) { TextField("From", fromText, "09:00") { fromText = it } }
            Box(Modifier.weight(1f)) { TextField("To", toText, "18:00") { toText = it } }
        }
        if (problem != null) Txt(problem, 12.sp, palette.ink2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val saved = valid?.getOrNull()
            Pill("Save", primary = true, enabled = saved != null) { saved?.let(onSave) }
            Pill("Cancel") { onCancel() }
        }
    }
}

/** `HH:mm` from minutes after midnight; 1440 shows as `24:00`. */
private fun clockText(minutes: Int): String = "${(minutes / 60).toString().padStart(2, '0')}:${(minutes % 60).toString().padStart(2, '0')}"

/** A labelled single-line text field, ruled like the rest of the app rather than filled like a web input. */
@Composable
internal fun TextField(
    label: String,
    value: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit,
) {
    val palette = LocalPalette.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Txt(label, 12.sp, palette.ink2, FontWeight.SemiBold)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = palette.ink, fontSize = 15.sp, fontFeatureSettings = "tnum, lnum"),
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
                    if (value.isEmpty()) Txt(placeholder, 15.sp, palette.ink2)
                    field()
                }
            },
        )
    }
}
