// The Gospel from Gravel Hill - shared code for the Android and iPhone apps:
// every screen, the content list, settings, saved files, alerts and the play queue.
// Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

// Where the app checks for new content (made by the website's own build with tools/build_catalog.py),
// and the app's GitHub page (filled in by the GitHub workflow from the repository name).
val catalogUrl: String = (findProperty("catalogUrl") as String?) ?: "https://gospel.fromgravelhill.ca/app/catalog.json"
val repoUrl: String = (findProperty("repoUrl") as String?) ?: ""

// Writes AppConfig.kt so both apps get the same addresses.
val generatedConfigDir = layout.buildDirectory.dir("generated/appConfig/commonMain/kotlin")
val generateAppConfig by tasks.registering {
    val outDir = generatedConfigDir
    val catalog = catalogUrl
    val repo = repoUrl
    inputs.property("catalogUrl", catalog)
    inputs.property("repoUrl", repo)
    outputs.dir(outDir)
    doLast {
        val file = outDir.get().file("ca/fromgravelhill/gospel/AppConfig.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            |// Made by the build (shared/build.gradle.kts). Do not edit.
            |package ca.fromgravelhill.gospel
            |
            |object AppConfig {
            |    const val CATALOG_URL = "$catalog"
            |    const val REPO_URL = "$repo"
            |}
            |""".trimMargin(),
        )
    }
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    // iPhone: real phones, and the simulator on both Apple silicon and Intel Macs.
    listOf(
        iosArm64(),
        iosSimulatorArm64(),
        iosX64(),
    ).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(generateAppConfig)
            dependencies {
                api(compose.runtime)
                api(compose.foundation)
                api(compose.ui)
                implementation(compose.components.resources)
                api(libs.compose.material3)
                implementation(libs.compose.material.icons.extended)
                implementation(libs.navigation.compose)
                api(libs.lifecycle.runtime.compose)
                implementation(libs.lifecycle.viewmodel.compose)
                implementation(libs.coil.compose)
                implementation(libs.coil.network.ktor3)
                implementation(libs.ktor.client.core)
                api(libs.okio)
                implementation(libs.kotlinx.serialization.json)
                api(libs.kotlinx.coroutines.core)
                // The Android app calls Prefs directly, so it needs to see this library too.
                api(libs.datastore.preferences.core)
            }
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.kotlinx.coroutines.android)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
    }
}

android {
    namespace = "ca.fromgravelhill.gospel.shared"
    compileSdk = 36
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

compose.resources {
    packageOfResClass = "ca.fromgravelhill.gospel.resources"
    generateResClass = always
}
