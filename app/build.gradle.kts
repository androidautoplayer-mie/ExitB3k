plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

/** Short commit this build was made from -- for the in-app update checker to compare against. */
fun gitSha(): String = runCatching {
    providers.exec { commandLine("git", "rev-parse", "--short=10", "HEAD") }.standardOutput.asText.get().trim()
}.getOrDefault("unknown")

/**
 * Release signing secrets: environment variable first, then Gradle property
 * (user-level ~/.gradle/gradle.properties, which lives outside this repo).
 * Nothing secret is committed -- keep the release keystore out of the repo too.
 */
fun signingSecret(name: String): String? =
    System.getenv(name)?.takeIf { it.isNotBlank() }
        ?: project.providers.gradleProperty(name).orNull?.takeIf { it.isNotBlank() }

android {
    namespace = "by.bmk"
    compileSdk = 34

    defaultConfig {
        applicationId = "by.bmk"
        minSdk = 29
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "GIT_SHA", "\"${gitSha()}\"")
    }

    buildFeatures {
        buildConfig = true
    }

    val releaseStoreFile = signingSecret("EXITB3K_STORE_FILE")
    val releaseStorePassword = signingSecret("EXITB3K_STORE_PASSWORD")
    val releaseKeyAlias = signingSecret("EXITB3K_KEY_ALIAS")
    val releaseKeyPassword = signingSecret("EXITB3K_KEY_PASSWORD")
    val releaseSigningReady = listOf(
        releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword
    ).all { !it.isNullOrBlank() }

    signingConfigs {
        // Committed on purpose (see .gitignore) so every debug build --
        // local, CI, anyone's machine -- signs with the same key. Without
        // this, each environment's auto-generated ~/.android/debug.keystore
        // differs, so swapping a locally-built APK for a CI-built one (or
        // vice versa) fails to install with INSTALL_FAILED_UPDATE_INCOMPATIBLE.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // Created only when all four secrets are present, so a plain
        // assembleDebug/CI build never fails on a missing release keystore.
        if (releaseSigningReady) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (releaseSigningReady) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":protocol"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.preference:preference-ktx:1.2.1")
    implementation("com.google.android.material:material:1.12.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.mockito:mockito-core:5.11.0")
}
