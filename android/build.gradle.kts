plugins {
    // AGP 9+ provides built-in Kotlin support (KGP), so the kotlin.android
    // plugin must NOT be applied. Declaring the Compose plugin at 2.2.10+ makes
    // Gradle align the built-in KGP to that version automatically.
    id("com.android.application") version "9.2.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}
