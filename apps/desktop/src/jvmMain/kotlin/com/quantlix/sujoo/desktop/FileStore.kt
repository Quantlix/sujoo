package com.quantlix.sujoo.desktop

import com.quantlix.sujoo.client.Store
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.util.Properties

/**
 * The per-user data folder, `%LOCALAPPDATA%\Quantlix\Sujoo` on Windows. It is deliberately not `%LOCALAPPDATA%\Sujoo`: the
 * per-user installer puts the program there, and data must not share a folder an uninstall cleans. `SUJOO_DATA_DIR` points a
 * test run somewhere else.
 */
fun appDir(): Path {
    val dir =
        System.getenv("SUJOO_DATA_DIR")?.let { Path.of(it) }
            ?: System.getenv("LOCALAPPDATA")?.let { Path.of(it, "Quantlix", "Sujoo") }
            ?: Path.of(System.getProperty("user.home"), ".sujoo")
    return Files.createDirectories(dir)
}

/** Settings in a properties file and the user's events in an append-only log, both on this computer only. */
class FileStore(
    dir: Path,
) : Store {
    private val settingsFile = dir.resolve("settings.properties")
    private val eventsFile = dir.resolve("events.log")

    // A settings file that can't be read starts Sujoo on its first-run screen, and saving there rewrites it.
    private val properties = Properties().apply { runCatching { Files.newBufferedReader(settingsFile).use(::load) } }

    override fun get(key: String): String? = properties.getProperty(key)

    override fun put(
        key: String,
        value: String,
    ) {
        properties.setProperty(key, value)
        // Written beside the file and moved over it: a kill mid-write leaves the old file or the new one, never half of one.
        val temp = settingsFile.resolveSibling("settings.properties.tmp")
        Files.newBufferedWriter(temp).use { properties.store(it, null) }
        Files.move(temp, settingsFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    // readLines replaces bytes it can't decode, so one damaged line never hides the rest of the log.
    override fun events(): List<String> = if (Files.exists(eventsFile)) eventsFile.toFile().readLines() else emptyList()

    override fun append(event: String) {
        Files.writeString(eventsFile, event + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.DSYNC)
    }
}
