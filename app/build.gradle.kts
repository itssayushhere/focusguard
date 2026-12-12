plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.focusguard"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.focusguard"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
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
