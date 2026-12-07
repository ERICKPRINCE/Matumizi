plugins {
    id("com.android.application")
    // No "org.jetbrains.kotlin.android" here: Kotlin is built into Android Gradle Plugin 9.
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "app.matumizi"

    // Compose 1.13 (Compose BOM 2026.11.01) needs compileSdk 37.1: Android 17 with its first minor release.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "app.matumizi"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    // Signing for the release APK that GitHub Actions builds (.github/workflows/build.yml). The workflow writes the
    // keystore to app/release-keystore.jks from a secret and passes the alias and two passwords in as environment
    // variables. Anywhere else (your own machine, a fork) they are missing or empty, and the release build is simply
    // left unsigned, as it was before. The exception is a GitHub Actions run without those secrets: it signs with the
    // runner's own debug key, so the run still gives an APK that can be installed.
    val releaseKeystore = file("release-keystore.jks")
    val releaseAlias = System.getenv("KEY_ALIAS").orEmpty()
    val signRelease = releaseKeystore.length() > 0 && releaseAlias.isNotEmpty()

    signingConfigs {
        if (signRelease) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("STORE_PASSWORD")
                keyAlias = releaseAlias
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (signRelease) {
                signingConfig = signingConfigs.getByName("release")
            } else if (System.getenv("GITHUB_ACTIONS") == "true") {
                // That debug key is made fresh on every run, so each such APK has to be installed over the last one
                // by uninstalling first. Add the four secrets to sign with your own key instead.
                signingConfig = signingConfigs.getByName("debug")
            }
        }
    }

    // Kotlin's JVM target follows targetCompatibility, so there is no separate kotlinOptions block any more.
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// Room writes a JSON copy of the database layout here on every build. Keep these files with the code:
// they are what a future migration is checked against.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))

    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")

    implementation("androidx.compose.ui:ui")
    // Named here because the motion work uses it directly (AnimatedVisibility, AnimatedContent, shared-element
    // transitions, animated list items) and should not depend on another library happening to pull it in.
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    // Room 2.7 merged room-ktx into room-runtime (room-ktx is now an empty artifact), so only these two remain.
    implementation("androidx.room:room-runtime:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    testImplementation("junit:junit:4.13.2")
}
