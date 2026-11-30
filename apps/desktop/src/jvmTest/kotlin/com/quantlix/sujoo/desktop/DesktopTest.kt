package com.quantlix.sujoo.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.quantlix.sujoo.client.Reminders
import com.quantlix.sujoo.client.SujooApp
import com.quantlix.sujoo.core.Settings
import com.quantlix.sujoo.core.cities.DAY_MS
import com.quantlix.sujoo.core.cities.MINUTE_MS
import com.quantlix.sujoo.core.cities.epochDay
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DesktopTest {
    private val screenshots = File("build/screenshots").apply { mkdirs() }

    /** A wall-clock time in Lahore (UTC+5) on 26 November 2026. */
    private fun lahore(
        hour: Int,
        minute: Int,
    ) = epochDay(2026, 11, 26) * DAY_MS + (hour * 60 + minute - 300) * MINUTE_MS

    @Test
    fun theStoreKeepsSettingsAndEventsAcrossRestarts() {
        val dir = Files.createTempDirectory("sujoo-store")
        FileStore(dir).run {
            put("settings", "pk-lahore|karachi|hanafi|0")
            append("1|2|prayed|pk-lahore/2026-11-26/dhuhr|0")
            append("2|3|undo|pk-lahore/2026-11-26/dhuhr|0")
        }
        val reopened = FileStore(dir)
        assertEquals("pk-lahore|karachi|hanafi|0", reopened.get("settings"))
        assertEquals(2, reopened.events().size)
        // A damaged settings file starts the app on its first-run screen instead of crashing it.
        dir.resolve("settings.properties").toFile().writeText("settings=\\u00zz")
        assertEquals(null, FileStore(dir).get("settings"))
        dir.toFile().deleteRecursively()
    }

    /** The core loop through the real screens: first run, the reminder, Prayed, Undo, Snooze, then Settings. */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun firstRunThenPrayedUndoAndSnooze() =
        runComposeUiTest {
            var now = lahore(13, 30)
            val shown = mutableListOf<String>()
            val store = FileStore(Files.createTempDirectory("sujoo-ui"))
            val reminders = Reminders(store, { now }) { title, body -> shown.add("$title · $body") }
            setContent { SujooApp(reminders, dark = true) }

            onNodeWithText("Where are you?").assertExists()
            onNodeWithText("Calculation method").assertDoesNotExist()
            onNodeWithText("Search").assertExists()
            onAllNodesWithText("Lahore, Pakistan").assertCountEquals(1)
            onNodeWithText("Lahore, Pakistan").performClick()
            // Pakistan's first-run suggestion is applied and can be changed.
            onNodeWithText("University of Islamic Sciences, Karachi").assertExists()
            onNodeWithText("Suggested for Pakistan.", substring = true).assertExists()
            onNodeWithText("Done").performClick()

            onNodeWithText("Open until 15:23 · 1 h 53 min left").assertExists()
            assertEquals(listOf("Dhuhr is open · Until 15:23"), shown)
            onNodeWithText("Prayed").performClick()
            onAllNodesWithText("✓ Prayed").assertCountEquals(2)
            now += MINUTE_MS
            onNodeWithText("Undo").performClick()
            now += MINUTE_MS
            onNodeWithText("30 min").performClick()
            onNodeWithText("Reminding you at 14:02").assertExists()
            assertEquals(3, store.events().size)
            assertEquals(1, shown.size)

            onNodeWithText("Settings").performClick()
            onNodeWithText("Test reminder").assertExists()
            onNodeWithText("Hanafi").assertExists()
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(screenshots, "settings-dark.png"))
            onNodeWithText("Send").performClick()
            now += MINUTE_MS
            reminders.tick()
            assertEquals("Sujoo test reminder · Reminders arrive like this on this computer.", shown.last())
            onNodeWithText("Done").performClick()
            onNodeWithText("Reminding you at 14:02").assertExists()
        }

    /**
     * The priority path for the new controls: choose exact coordinates with a time zone, then set office hours that skip a
     * reminder. Both are saved through the same Settings object the tray and other hosts use.
     */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun exactCoordinatesAndOfficeHoursSave() =
        runComposeUiTest {
            var now = lahore(13, 30)
            val store = FileStore(Files.createTempDirectory("sujoo-place"))
            val reminders = Reminders(store, { now }) { _, _ -> true }
            setContent { SujooApp(reminders, dark = true) }

            // The city list is the default, and the whole world is there now.
            onNodeWithText("City list").assertExists()
            onNodeWithText("Exact coordinates").performClick()
            onNodeWithText("Latitude").assertExists()
            onNodeWithText("Longitude").assertExists()
            onNodeWithText("Time zone").assertExists()

            // Another choice is the city list again, so a browser of the list is one tap away from the form.
            onNodeWithText("City list").performClick()
            onNodeWithText("Search").assertExists()
            onNodeWithText("Lahore, Pakistan").performClick()
            onNodeWithText("University of Islamic Sciences, Karachi").assertExists()
            onNodeWithText("Done").performClick()

            onNodeWithText("Settings").performClick()
            // Office hours are off by default, and the row says what turning them on does.
            onNodeWithText("Only in office hours").assertExists()
            onNodeWithText("Only in office hours").performClick()
            onNodeWithText("Mon–Fri · 09:00–18:00").assertExists()
            onNodeWithText("Done").performClick()

            val saved = assertNotNull(reminders.settings?.officeHours)
            assertEquals("Mon–Fri · 09:00–18:00", saved.summary())
            assertTrue(store.get("officeHours").orEmpty().startsWith("mon,tue,wed,thu,fri|09:00|18:00"))
            // Dhuhr's reminder at 13:00 is inside those hours, so the window is still due.
            assertEquals(
                "DUE",
                reminders.view
                    ?.current
                    ?.state
                    ?.name,
            )
        }

    /** Renders the Today view in both themes to build/screenshots, as evidence and as a smoke test of the shared UI on the JVM. */
    @Test
    fun theScreensRender() {
        fun shot(
            name: String,
            dark: Boolean,
            now: Long,
            prepare: (Reminders) -> Unit,
        ) {
            val reminders = Reminders(FileStore(Files.createTempDirectory("sujoo-shot")), { now }) { _, _ -> true }
            prepare(reminders)
            reminders.tick()
            ImageComposeScene(400, 660, Density(1f)) { SujooApp(reminders, dark) }.use { scene ->
                val png = assertNotNull(scene.render().encodeToData(EncodedImageFormat.PNG)).bytes
                File(screenshots, "$name-${if (dark) "dark" else "light"}.png").writeBytes(png)
                assertTrue(png.size > 5_000, "$name rendered blank")
            }
        }

        val settings = Settings("pk-lahore", "karachi", asrHanafi = true, offsetMin = 0)
        for (dark in listOf(false, true)) {
            shot("first-run", dark, lahore(13, 30)) {}
            shot("today-due", dark, lahore(13, 30)) { it.save(settings) }
            shot("today-between-windows", dark, lahore(9, 0)) { it.save(settings) }
            shot("today-prayed", dark, lahore(13, 30)) {
                it.save(settings)
                it.prayed(assertNotNull(it.view?.current))
            }
            // 00:30 on the 27th: a fresh day, with last night's Isha still open.
            shot("today-after-midnight", dark, lahore(24, 30)) { it.save(settings) }
        }
    }
}
