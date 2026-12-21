plugins {
    alias(libs.plugins.android.library)
}

// Actualizador de la distribución propia (PLAN.md, sección 7.3).
// No sabe de dónde salen los datos de la versión: se le pasa un ReleaseSource (Supabase o un JSON).
android {
    namespace = "com.gymapp.core.updater"
    compileSdk = 37
    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.junit)
}
