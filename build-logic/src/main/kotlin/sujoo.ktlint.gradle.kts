plugins {
    id("org.jlleitschuh.gradle.ktlint")
}

ktlint {
    version.set(
        the<VersionCatalogsExtension>()
            .named("libs")
            .findVersion("ktlint")
            .get()
            .requiredVersion,
    )
}
