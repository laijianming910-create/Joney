import java.util.Properties

// Stable signing for J's personal apps: one keystore shared by all projects,
// kept OUTSIDE the project at ../.signing/ (never in source zips) so every
// version has the same certificate and installs over the old one keeping data.
// If ../.signing/signing.properties is absent (e.g. building from a source
// zip), fall back to the default debug signing so the source still builds.
val signingPropsFile = rootProject.file("../.signing/signing.properties")
val signingProps = Properties().apply {
    if (signingPropsFile.exists()) signingPropsFile.inputStream().use { load(it) }
}
val hasStableSigning = signingPropsFile.exists() &&
    !signingProps.getProperty("storeFile").isNullOrBlank()

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.joney.app"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.joney.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"
    }

    signingConfigs {
        if (hasStableSigning) {
            create("stable") {
                storeFile = rootProject.file(
                    "../.signing/" + signingProps.getProperty("storeFile")
                )
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            if (hasStableSigning) signingConfig = signingConfigs.getByName("stable")
        }
        release {
            if (hasStableSigning) signingConfig = signingConfigs.getByName("stable")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}
