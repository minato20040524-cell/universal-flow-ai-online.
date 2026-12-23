plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.nexusstudio.vickith"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        // Jangan diawali "app.nexusstudio.nexus_studio": Velkith menolak file dari alamat seperti itu.
        applicationId = "app.nexusstudio.vickith"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }
    buildFeatures { compose = true; buildConfig = true }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Kunci uji. Untuk Play Store nanti memakai kunci milik pemilik aplikasi.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { it.systemProperty("potret", System.getenv("POTRET") ?: ""); it.maxHeapSize = "3g" }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    val media3 = "1.11.2"
    implementation("androidx.media3:media3-transformer:$media3")
    implementation("androidx.media3:media3-effect:$media3")
    implementation("androidx.media3:media3-common:$media3")
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    testImplementation("junit:junit:4.13.2")
    // Memotret layar tanpa HP.
    testImplementation("org.robolectric:robolectric:4.18.1")
}
