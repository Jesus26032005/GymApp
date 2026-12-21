import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// ID de cliente OAuth "Web" de Google Cloud (gratuito), el mismo configurado en Supabase ▸ Auth ▸ Google.
// En local.properties: google.webClientId=xxxx.apps.googleusercontent.com — sin él se oculta el botón de Google.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "com.gymapp"
    compileSdk = 37

    defaultConfig {
        // Identificador permanente de la app: revísalo antes de la primera versión pública
        // (la verificación de desarrolladores de Android lo vincula a tu cuenta).
        applicationId = "com.gymapp.android"
        minSdk = 26 // Health Connect requiere API 26+
        targetSdk = 36
        versionCode = 1
        versionName = "0.0.1"
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${localProps.getProperty("google.webClientId", "")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:evidence"))
    implementation(project(":core:engine"))
    implementation(project(":core:data"))
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
