// Plugin versions live ONLY here. Do not repeat a version in app/build.gradle.kts,
// and do not add buildscript { classpath(...kotlin-gradle-plugin...) } anywhere.
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}
