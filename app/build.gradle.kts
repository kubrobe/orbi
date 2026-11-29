plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.kubrobe.orbi"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kubrobe.orbi"
        minSdk = 26
        targetSdk = 35
        versionCode = 8
        versionName = "0.7.0"
        vectorDrawables { useSupportLibrary = true }
        // Only ship the languages Orbi supports (English, Uzbek Latin, Russian).
        resourceConfigurations += listOf("en", "uz", "ru")
    }

    // One fixed debug key (a public test key, never used for release) so every CI build installs over the last one.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    // Release signing comes only from environment variables (GitHub secrets). Nothing secret is in the repo.
    // Without them the release build is simply left unsigned.
    val releaseKeystore = System.getenv("ORBI_KEYSTORE_FILE")
    if (!releaseKeystore.isNullOrBlank()) {
        signingConfigs {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("ORBI_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ORBI_KEY_ALIAS")
                keyPassword = System.getenv("ORBI_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // No code shrinking (kept simple on purpose); the release differs from debug by signing only.
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (!releaseKeystore.isNullOrBlank()) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.sqlcipher.android)
    implementation(libs.androidx.sqlite)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    // Reads Payme statement PDFs on the phone (Apache License 2.0).
    implementation(libs.pdfbox.android)

    // Day 4: fingerprint lock, recurring payments in the background, home-screen widget.
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.haze)
    implementation(libs.mlkit.text)

    testImplementation(libs.junit)
}
