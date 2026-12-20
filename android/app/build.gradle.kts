import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

// ── Read local.properties at top-level (accessible in all blocks below) ──────
// Set these in local.properties (do NOT commit this file to git):
//   KEYSTORE_PATH=../classflow-release-key.jks
//   KEYSTORE_PASSWORD=your_store_password
//   KEY_ALIAS=classflow
//   KEY_PASSWORD=your_key_password
//
// Generate keystore once:
//   keytool -genkey -v -keystore classflow-release-key.jks \
//     -keyalg RSA -keysize 2048 -validity 10000 -alias classflow
val keystoreProps = Properties()
rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { keystoreProps.load(it) }
val keystorePath = keystoreProps.getProperty("KEYSTORE_PATH") ?: System.getenv("KEYSTORE_PATH")
val keystorePassword = keystoreProps.getProperty("KEYSTORE_PASSWORD") ?: System.getenv("KEYSTORE_PASSWORD")
val keystoreAlias = keystoreProps.getProperty("KEY_ALIAS") ?: System.getenv("KEY_ALIAS")
val keyPasswordProp = keystoreProps.getProperty("KEY_PASSWORD") ?: System.getenv("KEY_PASSWORD")
val hasKeystore = !keystorePath.isNullOrBlank() &&
    !keystorePassword.isNullOrBlank() &&
    !keystoreAlias.isNullOrBlank() &&
    !keyPasswordProp.isNullOrBlank()

android {
    namespace = "com.anish18.classflow"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.anish18.classflow"
        minSdk = 26
        targetSdk = 36
        versionCode = 20427
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    if (hasKeystore) {
        signingConfigs {
            create("release") {
                storeFile = file(keystorePath!!)
                storePassword = keystorePassword
                keyAlias = keystoreAlias
                keyPassword = keyPasswordProp
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Fail unsigned release builds intentionally unless release keystore credentials are configured
            signingConfig = if (hasKeystore) signingConfigs.getByName("release") else null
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

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // Core AndroidX
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.startup:startup-runtime:1.2.0")

    // Compose
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Phosphor Icons for iOS/SF-Symbols inspired iconography
    implementation("com.adamglin:phosphor-icon:1.0.0")

    // Navigation
    implementation("androidx.navigation:navigation-compose:2.8.9")

    // Hilt DI
    implementation("com.google.dagger:hilt-android:2.56.2")
    ksp("com.google.dagger:hilt-compiler:2.56.2")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    // Room Database
    val roomVersion = "2.7.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // Lifecycle Viewmodel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    // Coil Image Loading (Useful for backgrounds/wallpapers)
    implementation("io.coil-kt:coil-compose:2.5.0")

    // JSON Serialization
    implementation("com.google.code.gson:gson:2.11.0")

    // QR Code generation and decoding
    implementation("com.google.zxing:core:3.5.3")

    // Google Code Scanner for live camera QR scanning
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")

    // ML Kit Barcode Scanning for instant screenshot and bitmap scanning
    implementation("com.google.mlkit:barcode-scanning:17.3.0")

    // Jetpack Glance (Compose for App Widgets)
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")

    // Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.10.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
