// AGP 9 compiles Kotlin itself. The classpath entry raises its bundled Kotlin
// to the same version as the Compose compiler plugin.
buildscript {
    dependencies { classpath(libs.kotlin.gradle.plugin) }
}
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
