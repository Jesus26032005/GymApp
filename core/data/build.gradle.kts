import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// Credenciales de Supabase: solo URL y clave anon (pública por diseño; la seguridad la da RLS).
// Se leen de local.properties, que no se sube al repo:
//   supabase.url=https://xxxx.supabase.co
//   supabase.anonKey=eyJ...
// Sin ellas la app funciona 100 % offline y la sincronización queda desactivada.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "com.gymapp.core.data"
    compileSdk = 37
    defaultConfig {
        minSdk = 26
        buildConfigField("String", "SUPABASE_URL", "\"${localProps.getProperty("supabase.url", "")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${localProps.getProperty("supabase.anonKey", "")}\"")
    }
    buildTypes {
        // Solo para probar el actualizador en depuración: un JSON con las columnas de app_release,
        // p. ej. updater.manifestUrl=http://10.0.2.2:8000/release.json (o -Pupdater.manifestUrl=...). En release se usa siempre Supabase.
        debug {
            buildConfigField("String", "UPDATER_MANIFEST_URL", "\"${providers.gradleProperty("updater.manifestUrl").orNull ?: localProps.getProperty("updater.manifestUrl", "")}\"")
        }
        release {
            buildConfigField("String", "UPDATER_MANIFEST_URL", "\"\"")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        buildConfig = true
    }
}

ksp {
    // Esquema versionado de Room: necesario para escribir y probar migraciones
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    api(project(":core:model"))
    api(project(":core:engine")) // la API pública expone GeneratedRoutine
    api(project(":core:updater")) // expone ReleaseSource
    api(libs.androidx.health.connect) // la app usa el contrato de permisos de Health Connect

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.core)

    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.auth)
    implementation(libs.supabase.functions)
    implementation(libs.ktor.client.okhttp)

    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
