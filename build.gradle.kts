plugins {
    alias(libs.plugins.spotless)
}

// Formatting and linting live at the root so a future `worker` module is covered
// by adding nothing more than its source directory.
spotless {
    kotlin {
        target("*/src/**/*.kt")
        ktlint(libs.versions.ktlint.get())
    }
    kotlinGradle {
        target("*.gradle.kts", "*/*.gradle.kts")
        ktlint(libs.versions.ktlint.get())
    }
}

allprojects {
    dependencyLocking {
        lockAllConfigurations()
        // An unlocked configuration fails the build instead of silently resolving new versions.
        lockMode = LockMode.STRICT
    }
}
