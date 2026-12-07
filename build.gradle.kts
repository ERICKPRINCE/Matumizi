// Top-level build file. Plugin versions are set here; the app module applies them by id.
//
// Kotlin: since Android Gradle Plugin 9 the Kotlin compiler is built in, so the "org.jetbrains.kotlin.android"
// plugin is gone. AGP's own default Kotlin is only 2.2.10. Gradle lines the built-in Kotlin up with the highest
// Kotlin plugin version declared in this block, so the Compose compiler plugin below (which must match the
// Kotlin version anyway) is what sets Kotlin to 2.4.21. KSP 2.3.12 supports Kotlin 2.3.20 to 2.4.x.
plugins {
    id("com.android.application") version "9.5.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("com.google.devtools.ksp") version "2.3.12" apply false
}
