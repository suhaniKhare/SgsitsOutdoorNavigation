import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val envProperties = Properties().apply {
    val envFile = rootProject.file(".env")
    if (envFile.exists()) {
        envFile.inputStream().use { load(it) }
    }
}

val googleMapsApiKey = envProperties.getProperty("GOOGLE_MAPS_API_KEY", "")

android {
    namespace = "com.example.sgsitsoutdoornavigation"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.example.sgsitsoutdoornavigation"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        manifestPlaceholders["googleMapsApiKey"] = googleMapsApiKey

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}



//dependencies {
//    // Standard UI Libraries
//    implementation(libs.appcompat)
//    implementation(libs.material)
//    implementation(libs.activity)
//    implementation(libs.constraintlayout)
//
//    // CameraX (Essential for your previewView)
//    implementation("androidx.camera:camera-camera2:1.4.2")
//    implementation("androidx.camera:camera-lifecycle:1.4.2")
//    implementation("androidx.camera:camera-view:1.4.2")
//
//    // ARCore (The Brain)
//    implementation("com.google.ar:core:1.42.0") // Updated to match Geospatial requirements
//
//    // Google Maps & Location (The Map)
//    implementation("com.google.android.gms:play-services-maps:18.2.0")
//    implementation("com.google.android.gms:play-services-location:21.2.0")
//
//    implementation("com.google.ar:core:1.43.0")
//
//    implementation("com.gorisse.thomas.sceneform:sceneform:1.23.0")
//    implementation("com.gorisse.thomas.sceneform:sceneform-ux:1.23.0")
//
//    // Utility for Polyline Decoding (needed for OSRM)
//    implementation("com.google.maps.android:android-maps-utils:3.8.2")
//    implementation(libs.core)
//    implementation(libs.sceneform.ux)
//    implementation(libs.assets)
//
//    // Testing
//    testImplementation(libs.junit)
//    androidTestImplementation(libs.ext.junit)
//    androidTestImplementation(libs.espresso.core)
//}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)

    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")

    implementation("com.google.ar:core:1.31.0")
    implementation("com.gorisse.thomas.sceneform:sceneform:1.23.0")
    implementation("com.gorisse.thomas.sceneform:ux:1.23.0")

    implementation("com.google.android.gms:play-services-maps:18.2.0")
    implementation("com.google.android.gms:play-services-location:21.2.0")
    implementation("com.google.maps.android:android-maps-utils:3.8.2")

    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
