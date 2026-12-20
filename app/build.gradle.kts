plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val wifi = providers.gradleProperty("firebaseWifi").orNull == "true"
if (!wifi && file("google-services.json").isFile) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "com.example.stacjecenypaliw"
    compileSdk = 34
    sourceSets["main"].assets.srcDir(rootProject.file("functions/catalog"))

    defaultConfig {
        applicationId = "com.example.stacjecenypaliw"
        minSdk = 26
        targetSdk = 34
        versionCode = 6
        versionName = "0.5.1"
        manifestPlaceholders["pumLabel"] = "@string/app_name"
        buildConfigField("String", "LOCAL_HOST", "\"10.0.2.2\"")
        buildConfigField("boolean", "FIREBASE_EMULATORS", "false")
    }

    buildTypes {
        debug {
            if (wifi) {
                val separate = providers.gradleProperty("wifiSeparate").orNull == "true"
                applicationIdSuffix = if (separate) ".wifi.plus" else ".wifi"
                manifestPlaceholders["pumLabel"] = if (separate) "Tankoo Wi-Fi ON+" else "Tankoo Wi-Fi"
                buildConfigField("String", "LOCAL_HOST", "\"127.0.0.1\"")
            }
            val useEmulators = wifi || providers.gradleProperty("firebaseEmulators").orNull == "true"
            buildConfigField("boolean", "FIREBASE_EMULATORS", useEmulators.toString())
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.gson)
    implementation(libs.okhttp)
    implementation(libs.firebase.firestore)
    implementation(libs.coroutines.tasks)
    implementation(libs.maplibre)
    implementation(libs.firebase.functions)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.icons)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)

    testImplementation(libs.junit)
}
