import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Release signing is read from keystore.properties (not committed).
// The key is the original xManager xC3FFF0E certificate, so 6.0 upgrades 5.9 in place.
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

// Local-only download link key. Not committed; CI passes it as a secret instead.
val secretsPropsFile = rootProject.file("secrets.properties")
val secretsProps = Properties().apply {
    if (secretsPropsFile.exists()) secretsPropsFile.inputStream().use { load(it) }
}

android {
    namespace = "com.xc3fff0e.xmanager"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.xc3fff0e.xmanager"
        minSdk = 24
        targetSdk = 36
        // Date-based code, plus the hour for builds shipped on the same day.
        versionCode = 26122817
        versionName = "6.1"
        vectorDrawables { useSupportLibrary = true }
        // The download link key is never written in the source. Locally it comes
        // from secrets.properties (gitignored); in CI from the DOWNLOAD_SECRET
        // repository secret. Builds without it still compile, but cannot sign
        // links, so tell the developer loudly instead of failing silently.
        val downloadSecret = (System.getenv("DOWNLOAD_SECRET")
            ?: secretsProps.getProperty("downloadSecret") ?: "").trim()
        if (downloadSecret.isEmpty() && gradle.startParameter.taskNames.any { it.contains("Release", true) }) {
            logger.warn("DOWNLOAD_SECRET is not set: this build cannot sign download links.")
        }
        buildConfigField("String", "DOWNLOAD_SECRET", "\"$downloadSecret\"")
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
                storeType = keystoreProps.getProperty("storeType") ?: "PKCS12"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (keystorePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            // Sign debug builds with the same key so they can be installed over
            // an existing xManager 5.9 install as well.
            if (keystorePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        // BuildConfig.VERSION_NAME is the single source for the User-Agent and
        // the version fallbacks, so the version lives in exactly one place.
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    // Coil 3 needs a network fetcher module before it can load http(s) images.
    implementation(libs.coil.network.okhttp)

    // Rewarded video ads, as in xManager 5.9 (see Settings > Advanced > Support ads).
    implementation(libs.play.services.ads)
}
