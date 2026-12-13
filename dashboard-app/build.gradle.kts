// The native dashboard app: Home Assistant dashboards, rendered natively, as an app of its own installed alongside the
// official companion app. Built from :dashboard (UI and data) and :common (server, authentication, connection).
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.homeassistant.android.common)
    alias(libs.plugins.homeassistant.android.compose)
    alias(libs.plugins.aboutlibraries)
}

// The app's version mirrors the Home Assistant release whose frontend it ports (see progress.md, "Upstream versions
// tracked"), so "2026.7.4-1" is the first release of the port of Home Assistant 2026.7.4. Bump HOME_ASSISTANT_VERSION
// when the port moves to a newer frontend, which resets APP_RELEASE to 1; bump APP_RELEASE for the app's own releases
// in between.
val homeAssistantVersion = "2026.7.4"
val appRelease = 1

/** Play's version code: year, month, patch and the app's release, so 2026.7.4-1 is 202607041. */
fun versionCodeOf(haVersion: String, release: Int): Int {
    val (year, month, patch) = haVersion.split(".").map(String::toInt)
    require(month in 1..12 && patch in 0..99 && release in 1..9) { "Version $haVersion-$release doesn't fit the code" }
    return year * 100_000 + month * 1_000 + patch * 10 + release
}

// The upload key's location and passwords, kept out of the repo: dashboard-app/keystore.properties (gitignored), or
// the file HASTE_KEYSTORE_PROPERTIES names. Keys: storeFile, storePassword, keyAlias, keyPassword.
val keystoreProperties = (System.getenv("HASTE_KEYSTORE_PROPERTIES")?.let(::file) ?: file("keystore.properties"))
    .takeIf { it.exists() }
    ?.let { propertiesFile -> Properties().apply { propertiesFile.inputStream().use(::load) } }

android {
    namespace = "net.jeremycasey.homeassistantnative"

    defaultConfig {
        applicationId = "net.jeremycasey.haste"
        targetSdk = libs.versions.androidSdk.target.get().toInt()
        versionCode = versionCodeOf(homeAssistantVersion, appRelease)
        versionName = "$homeAssistantVersion-$appRelease"
    }

    signingConfigs {
        if (keystoreProperties != null) {
            create("upload") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        named("debug") {
            applicationIdSuffix = ".debug"
        }
        // Not debuggable, so it starts and runs at full speed. Signed with the upload key when keystore.properties is
        // there; without it, with the debug key, so it still installs for testing (`:dashboard-app:installRelease`).
        // Play refuses a debug-signed upload, so such a build can't be published by mistake.
        named("release") {
            signingConfig = signingConfigs.findByName("upload") ?: signingConfigs.getByName("debug").also {
                logger.warn("HAste: no keystore.properties, the release build is signed with the debug key")
            }
            // Shrunk and optimized by R8: less code to load and compile makes it start faster
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

// The licenses screen lists the dependencies, plus the Home Assistant projects the app is built from and ports
// (licenses/libraries/*.json), which aren't dependencies Gradle can see.
aboutLibraries {
    collect {
        configPath = file("licenses")
    }
}

dependencies {
    implementation(project(":common"))
    implementation(project(":dashboard"))
    implementation(project(":dashboard-core"))

    implementation(libs.activity.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.navigation.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.coil.compose)
    implementation(libs.coil.okhttp)
    implementation(libs.aboutlibraries.compose.m3)
}
