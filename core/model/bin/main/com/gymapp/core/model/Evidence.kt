package com.gymapp.core.model

/** Nivel de evidencia mostrado al usuario en la hoja "¿Por qué?". */
enum class EvidenceLevel(val code: String, val labelEs: String) {
    HIGH("high", "Alta"),
    MODERATE("moderate", "Moderada"),
    LOW("low", "Baja"),
}

/**
 * Regla citable que justifica una decisión del motor de rutinas.
 * El [code] es la clave compartida con la tabla `evidence_rule` de Supabase.
 */
data class EvidenceRule(
    val code: String,
    val statementEs: String,
    val level: EvidenceLevel,
    val citation: String,
    val url: String? = null,
)
