import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Setzt nur der Release-Bau (scripts/release.sh). Im Repo liegt nichts zum Signieren.
fun environment(name: String) = providers.environmentVariable(name)

val releaseKeystore = environment("MYOSOTIS_KEYSTORE").orNull

android {
    namespace = "io.github.zinni0.myosotis.app"
    // Compose verlangt mindestens 37.1.
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 2
            }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "io.github.zinni0.myosotis"
        minSdk = 26
        targetSdk = 37
        versionCode = environment("MYOSOTIS_VERSION_CODE").orNull?.toInt() ?: 1
        versionName = environment("MYOSOTIS_VERSION_NAME").orNull ?: "0.1.0"
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                val password = environment("MYOSOTIS_KEYSTORE_PASSWORD").get()
                storeFile = file(releaseKeystore)
                storePassword = password
                keyAlias = "myosotis"
                keyPassword = password
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Ohne Schlüssel bleibt die APK unsigniert, nie mit dem Debug-Schlüssel signiert.
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions.jvmTarget = JvmTarget.JVM_17
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.activity.compose)
    implementation(libs.work.runtime)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
