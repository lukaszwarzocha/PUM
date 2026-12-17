import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

if (file("google-services.json").isFile) {
    apply(plugin = "com.google.gms.google-services")
}

val mapProperties = Properties().apply {
    val source = rootProject.file("local.properties")
    if (source.isFile) source.inputStream().use { load(it) }
}
val mapsKey = mapProperties.getProperty("MAPS_API_KEY", "").trim()

android {
    namespace = "com.example.stacjecenypaliw"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.stacjecenypaliw"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "0.3.0"
        manifestPlaceholders["mapsKey"] = mapsKey
        buildConfigField("boolean", "GOOGLE_MAP", mapsKey.isNotEmpty().toString())
        buildConfigField("boolean", "FIREBASE_EMULATORS", "false")
    }

    buildTypes {
        debug {
            val useEmulators = providers.gradleProperty("firebaseEmulators").orNull == "true"
            buildConfigField("boolean", "FIREBASE_EMULATORS", useEmulators.toString())
        }
        release {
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
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.coroutines.tasks)
    implementation(libs.osmdroid)
    implementation(libs.google.maps)
    implementation(libs.firebase.functions)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.icons)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
