package com.quantlix.sujoo.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.quantlix.sujoo.client.Reminders
import com.quantlix.sujoo.client.SettingRow
import com.quantlix.sujoo.client.SujooApp
import com.quantlix.sujoo.client.Toggle
import com.quantlix.sujoo.client.countdown
import com.quantlix.sujoo.client.label
import com.quantlix.sujoo.core.Settings
import com.quantlix.sujoo.core.cities.CITIES
import com.quantlix.sujoo.core.cities.City
import com.quantlix.sujoo.core.cities.MINUTE_MS
import com.quantlix.sujoo.core.cities.cityById
import com.quantlix.sujoo.core.cities.nearestCities
import com.quantlix.sujoo.core.events.State
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.awt.Dimension
import java.awt.SystemTray
import java.awt.TrayIcon
import javax.swing.SwingUtilities

/** The Sujoo mark as the site's favicon draws it: the instrument crescent on night, with a dot while a reminder is due. */
private class SujooIcon(
    private val due: Boolean,
) : Painter() {
    override val intrinsicSize = Size(40f, 40f)

    override fun DrawScope.onDraw() {
        scale(size.width / 40f, size.height / 40f, pivot = Offset.Zero) {
            drawRoundRect(NIGHT, size = Size(40f, 40f), cornerRadius = CornerRadius(10f))
            drawPath(CRESCENT, GOLD)
            if (due) {
                drawCircle(NIGHT, 10f, Offset(30f, 30f))
                drawCircle(GOLD, 7f, Offset(30f, 30f))
            }
        }
    }

    private companion object {
        val NIGHT = Color(0xFF05070D)
        val GOLD = Color(0xFFF2C879)
        val CRESCENT = PathParser().parsePathString("M20 7A13 13 0 1 0 32.68 22.85A10.56 10.56 0 1 1 20 7Z").toPath()
    }
}

private fun trayIcon(): TrayIcon? = if (SystemTray.isSupported()) SystemTray.getSystemTray().trayIcons.firstOrNull() else null

/** A few bundled cities around the active one, for a one-click switch from the tray. */
private fun nearbyChoices(
    activeId: String,
    limit: Int = 6,
): List<City> {
    val active = cityById(activeId)
    val home = CITIES.firstOrNull { it.country == active?.country } ?: CITIES.first()
    val seeds = nearestCities(active?.lat ?: home.lat, active?.lon ?: home.lon, limit).map { it.first }
    return (listOfNotNull(active) + seeds).distinctBy { it.id }.take(limit)
}

/** Switching mid-day keeps the method and school, and starts a fresh day if the civil date changed. */
private fun switchCity(
    reminders: Reminders,
    settings: Settings,
    city: City,
) {
    if (city.id == settings.cityId) return
    reminders.save(settings.withCity(city.id))
}

/**
 * Shows a Windows notification through the tray icon and answers whether there was an icon to show it. This goes to the AWT icon
 * directly: Compose's TrayState silently drops a notification sent before its collector is attached, which is exactly the reminder
 * owed when Sujoo starts at sign-in.
 */
private fun notify(
    title: String,
    body: String,
): Boolean {
    val icon = trayIcon() ?: return false
    icon.displayMessage(title, body, TrayIcon.MessageType.NONE)
    return true
}

/** `--background` is how the sign-in entry starts Sujoo: in the notification area, with no window. */
fun main(args: Array<String>) {
    val dir = appDir()
    val showRequests = mutableIntStateOf(0)
    // A second launch only asks the running Sujoo to show its window.
    if (!singleInstance(dir) { SwingUtilities.invokeLater { showRequests.intValue++ } }) return
    val store = FileStore(dir)

    application {
        var visible by remember { mutableStateOf("--background" !in args) }
        val reminders = remember { Reminders(store, System::currentTimeMillis, ::notify) }
        val windowState = rememberWindowState(size = DpSize(400.dp, 660.dp))

        LaunchedEffect(Unit) {
            // A reminder may be owed the moment Sujoo starts, so the first tick waits for the tray icon that shows it.
            withTimeoutOrNull(5_000) { while (trayIcon() == null) delay(50) }
            while (true) {
                val next = reminders.tick()
                val now = System.currentTimeMillis()
                // Never trust a long timer across sleep: wake at least on every minute and read the wall clock again.
                delay((minOf(next, (now / MINUTE_MS + 1) * MINUTE_MS) - now).coerceIn(200, MINUTE_MS))
            }
        }
        LaunchedEffect(showRequests.intValue) {
            if (showRequests.intValue > 0) {
                visible = true
                windowState.isMinimized = false
            }
        }

        val view = reminders.view
        val current = view?.current
        val name = current?.instance?.prayer?.label
        val next = view?.next
        val city = view?.city?.name
        val tooltip =
            when {
                view == null -> "Sujoo · choose your city"
                current != null && current.state != State.PRAYED -> "$name is open until ${current.endClock} · $city"
                next == null -> "Sujoo"
                else -> "${next.instance.prayer.label} at ${next.startClock} · in ${countdown(next.instance.start - reminders.now)} · $city"
            }
        val due = current?.state == State.DUE
        Tray(
            icon = remember(due) { SujooIcon(due) },
            tooltip = tooltip,
            onAction = { showRequests.intValue++ },
            menu = {
                if (current != null) {
                    if (current.state == State.PRAYED) {
                        Item("Undo prayed for $name", onClick = { reminders.undo(current) })
                    } else {
                        Item("Mark $name as prayed", onClick = { reminders.prayed(current) })
                        for (minutes in current.snoozeOptions) {
                            Item("Remind me in ${countdown(minutes * MINUTE_MS)}", onClick = { reminders.snooze(current, minutes) })
                        }
                    }
                    Separator()
                }
                // The city list, reachable without opening the window. Choosing one is the same save the app makes.
                val settings = reminders.settings
                if (settings != null) {
                    Item("City · ${view?.city?.name ?: "choose"}", onClick = { showRequests.intValue++ })
                    for (near in nearbyChoices(settings.cityId)) {
                        val mark = if (near.id == settings.cityId) "✓ " else "   "
                        Item("$mark${near.name}, ${near.countryName}", onClick = { switchCity(reminders, settings, near) })
                    }
                    Separator()
                }
                Item("Open Sujoo", onClick = { showRequests.intValue++ })
                Item("Quit", onClick = ::exitApplication)
            },
        )

        Window(
            onCloseRequest = {
                visible = false
                // Said once: closing the window does not stop the reminders.
                if (store.get("trayHint") == null) {
                    store.put("trayHint", "shown")
                    notify("Sujoo is still running", "It stays in the notification area to remind you. Quit from its menu there.")
                }
            },
            visible = visible,
            title = "Sujoo",
            icon = remember { SujooIcon(due = false) },
            state = windowState,
        ) {
            window.minimumSize = Dimension(380, 520)
            LaunchedEffect(showRequests.intValue) {
                if (showRequests.intValue > 0) {
                    // Windows won't let a background process take the foreground; passing through topmost still raises the window.
                    window.isAlwaysOnTop = true
                    window.toFront()
                    window.isAlwaysOnTop = false
                }
            }
            SujooApp(reminders) { AutostartRow() }
        }
    }
}

@Composable
private fun AutostartRow() {
    var state by remember { mutableStateOf(Autostart.state()) }
    var refused by remember { mutableStateOf(false) }
    val caption =
        when {
            state == Autostart.State.UNAVAILABLE -> "Available once Sujoo is installed."
            state == Autostart.State.OFF_IN_WINDOWS -> "Turned off in Windows Settings, under Apps and then Startup. Turn it on there."
            refused -> "Windows didn't keep this setting. Your organisation may manage startup apps."
            else -> "Sujoo starts quietly in the notification area when you sign in to Windows."
        }
    SettingRow("Start at sign-in", caption) {
        val locked = state == Autostart.State.UNAVAILABLE || state == Autostart.State.OFF_IN_WINDOWS
        Toggle(state == Autostart.State.ON, "Start at sign-in", enabled = !locked) { wanted ->
            state = Autostart.set(wanted)
            refused = (state == Autostart.State.ON) != wanted
        }
    }
}
