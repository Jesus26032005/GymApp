# Reglas de R8.
# Credential Manager carga el proveedor de Play Services por reflexión (recomendado por Google)
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
# supabase-kt, Ktor y kotlinx.serialization incluyen sus propias reglas de consumidor.
# Si el APK release falla al (de)serializar, añadir aquí las reglas que indique el error.
