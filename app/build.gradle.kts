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

// Versión: el pipeline de releases pasa -Pgymapp.versionName=1.2.3 (del tag v1.2.3).
// versionCode = mayor·10000 + menor·100 + parche, siempre creciente (1.2.3 → 10203). Sin la propiedad: 0.0.1 (1).
val releaseVersion: String? = providers.gradleProperty("gymapp.versionName").orNull
fun versionCodeOf(version: String): Int {
    val parts = Regex("^(\\d+)\\.(\\d+)\\.(\\d+)$").matchEntire(version)?.groupValues?.drop(1)?.map(String::toInt)
        ?: error("gymapp.versionName debe ser X.Y.Z sin sufijos (recibido: $version)")
    val (major, minor, patch) = parts
    require(minor < 100 && patch < 100 && major < 2100) { "Menor y parche deben ser < 100 y mayor < 2100" }
    return major * 10_000 + minor * 100 + patch
}

// Firma de release: variables de entorno (CI) o keystore.properties (local). Nunca en el repo.
// Sin ellas, assembleRelease genera un APK sin firmar que no se puede instalar ni publicar.
val keystoreProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun signingValue(env: String, prop: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() } ?: keystoreProps.getProperty(prop)?.takeIf { it.isNotBlank() }
val releaseStoreFile = signingValue("GYMAPP_KEYSTORE_FILE", "storeFile")

android {
    namespace = "com.gymapp"
    compileSdk = 37

    defaultConfig {
        // Identificador permanente de la app: revísalo antes de la primera versión pública
        // (la verificación de desarrolladores de Android lo vincula a tu cuenta).
        applicationId = "com.gymapp.android"
        minSdk = 26 // Health Connect requiere API 26+
        targetSdk = 36
        versionCode = releaseVersion?.let(::versionCodeOf) ?: 1
        versionName = releaseVersion ?: "0.0.1"
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${localProps.getProperty("google.webClientId", "")}\"")
    }

    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile)
                storePassword = signingValue("GYMAPP_KEYSTORE_PASSWORD", "storePassword")
                keyAlias = signingValue("GYMAPP_KEY_ALIAS", "keyAlias")
                keyPassword = signingValue("GYMAPP_KEY_PASSWORD", "keyPassword")
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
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

    // Política de privacidad y términos: un solo original en docs/legal (también para GitHub Pages)
    sourceSets["main"].assets.srcDir(rootProject.file("docs/legal"))
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:evidence"))
    implementation(project(":core:engine"))
    implementation(project(":core:data"))
    implementation(project(":core:updater"))
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.junit)
}
