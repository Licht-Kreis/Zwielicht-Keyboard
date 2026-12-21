buildscript {
    dependencies {
        // AGP 9.5 bundles an older Kotlin plugin that uses deprecated Gradle APIs.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}

plugins {
    id("com.android.application") version "9.5.3" apply false
}
