package com.quantlix.sujoo.desktop

/**
 * Launch at sign-in through the per-user Run key (desktop-widget W8). The state is always read back from Windows and never
 * remembered, so the toggle can't say "on" while Windows says "off". Windows gives no promise about how soon after sign-in it runs.
 */
object Autostart {
    enum class State { UNAVAILABLE, OFF, ON, OFF_IN_WINDOWS }

    private const val RUN = """HKCU\Software\Microsoft\Windows\CurrentVersion\Run"""
    private const val APPROVED = """HKCU\Software\Microsoft\Windows\CurrentVersion\Explorer\StartupApproved\Run"""
    private const val NAME = "Sujoo"

    /** The installed launcher. Null in a development run, which has nothing stable to register. */
    private val launcher: String? =
        System.getProperty("jpackage.app-path")?.takeIf { System.getProperty("os.name").startsWith("Windows") }

    fun state(): State {
        val launcher = launcher ?: return State.UNAVAILABLE
        if (value(RUN)?.contains(launcher, ignoreCase = true) != true) return State.OFF
        // Task Manager and Settings switch a startup app off here, in a binary value whose first byte is odd when it is disabled.
        val approved =
            value(APPROVED)
                ?.trim()
                ?.substringAfterLast(' ')
                ?.take(2)
                ?.toIntOrNull(16) ?: return State.ON
        return if (approved % 2 == 1) State.OFF_IN_WINDOWS else State.ON
    }

    /** Asks Windows, then reports what Windows actually kept. Never re-enables an app the user switched off in Windows itself. */
    fun set(on: Boolean): State {
        val launcher = launcher ?: return State.UNAVAILABLE
        // reg.exe wants the quotes around a path with spaces escaped.
        if (on) {
            reg(
                "add",
                RUN,
                "/v",
                NAME,
                "/t",
                "REG_SZ",
                "/d",
                "\\\"$launcher\\\" --background",
                "/f",
            )
        } else {
            reg("delete", RUN, "/v", NAME, "/f")
        }
        return state()
    }

    private fun value(key: String): String? = reg("query", key, "/v", NAME)?.lineSequence()?.firstOrNull { it.trim().startsWith(NAME) }

    /** The output of `reg.exe`, which ships with Windows, or null when it fails. */
    private fun reg(vararg args: String): String? =
        runCatching {
            val process = ProcessBuilder("reg", *args).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText()
            output.takeIf { process.waitFor() == 0 }
        }.getOrNull()
}
