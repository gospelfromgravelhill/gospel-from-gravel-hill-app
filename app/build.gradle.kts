// The Gospel from Gravel Hill - Android app
// Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// ---------------------------------------------------------------
// App version. Raise the last number by 1 for every new release.
// The version code is worked out from it (0.0.1 -> 1, 0.1.0 -> 100, 1.2.3 -> 10203).
// ---------------------------------------------------------------
val appVersion = "0.0.6"

val versionParts = appVersion.split(".").map { it.toInt() }
val appVersionCode = versionParts[0] * 10000 + versionParts[1] * 100 + versionParts[2]

// Where the app checks for new content (made by the website's own build with tools/build_catalog.py),
// and the app's GitHub page (filled in by the GitHub workflow from the repository name).
val catalogUrl: String = (findProperty("catalogUrl") as String?) ?: "https://gospel.fromgravelhill.ca/app/catalog.json"
val repoUrl: String = (findProperty("repoUrl") as String?) ?: ""

// The Google Play bundle is built with -PforPlay=true. Google Play apps may only be updated by
// Google Play, so that version has no link to the downloads on GitHub.
val forPlay: Boolean = (findProperty("forPlay") as String?) == "true"

// Release signing: the GitHub workflow writes keystore.properties from the repository secrets.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val hasReleaseKey = keystoreProps.getProperty("storeFile")?.let { rootProject.file(it).exists() } == true

android {
    namespace = "ca.fromgravelhill.gospel"
    compileSdk = 36

    defaultConfig {
        applicationId = "ca.fromgravelhill.gospel"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersion
        buildConfigField("String", "CATALOG_URL", "\"$catalogUrl\"")
        buildConfigField("String", "REPO_URL", "\"$repoUrl\"")
        buildConfigField("boolean", "FOR_PLAY", "$forPlay")
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseKey) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.browser)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
}
