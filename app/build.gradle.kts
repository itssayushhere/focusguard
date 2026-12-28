import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Release signing: keystore.properties + release.jks sit in the project root, never in git.
val keystoreProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "com.focusguard"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.focusguard"
        minSdk = 26
        targetSdk = 36
        versionCode = 6
        versionName = "1.5"
    }
    buildFeatures { buildConfig = true }
    // Google Play bans making an app hard to turn off or uninstall, so "play" ships without those guards.
    flavorDimensions += "store"
    productFlavors {
        create("full") { isDefault = true; buildConfigField("boolean", "GUARDED", "true") }
        create("play") { buildConfigField("boolean", "GUARDED", "false") }
    }
    signingConfigs {
        if (keystoreProps.isNotEmpty()) create("release") {
            storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }
    buildTypes {
        release { signingConfigs.findByName("release")?.let { signingConfig = it } }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}

// Pass -Pscreens=<dir> to save screenshots from ScreensTest.
tasks.withType<Test>().configureEach {
    // Robolectric downloads android-all itself; same mirror as settings.gradle.kts.
    systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2/")
    project.findProperty("screens")?.let { systemProperty("screens.dir", it) }
}
