package com.gymapp.feature.health

import android.content.Context

/** En la versión publicada no hay datos de prueba ni permisos de escritura. */
object DebugHealth {
    const val available = false
    val writePermissions: Set<String> = emptySet()
    @Suppress("UNUSED_PARAMETER")
    suspend fun seed(context: Context) = Unit
}
