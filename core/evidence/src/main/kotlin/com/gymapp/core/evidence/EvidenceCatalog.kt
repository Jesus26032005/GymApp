package com.gymapp.core.evidence

import com.gymapp.core.model.EvidenceLevel
import com.gymapp.core.model.EvidenceLevel.HIGH
import com.gymapp.core.model.EvidenceLevel.LOW
import com.gymapp.core.model.EvidenceLevel.MODERATE
import com.gymapp.core.model.EvidenceRule

/**
 * Catálogo de reglas de evidencia (PLAN.md §2.2).
 * Debe mantenerse en sincronía con `supabase/seed.sql`; lo verifica EvidenceCatalogTest.
 */
object EvidenceCatalog {

    private const val ACSM_2026 =
        "ACSM Position Stand 2026 — Resistance Training Prescription for Muscle Function, Hypertrophy, and Physical Performance in Healthy Adults"
    private const val ACSM_URL = "https://acsm.org/resistance-training-guidelines-update-2026/"
    private const val WHO_2020 = "OMS 2020 — Directrices sobre actividad física y comportamiento sedentario"
    private const val WHO_URL = "https://www.ncbi.nlm.nih.gov/books/NBK566048/"

    const val HEALTH_MIN_2D = "HEALTH_MIN_2D"
    const val CARDIO_150 = "CARDIO_150"
    const val OLDER_BALANCE = "OLDER_BALANCE"
    const val FREQ_2X = "FREQ_2X"
    const val VOL_START_10 = "VOL_START_10"
    const val VOL_ADV_12_20 = "VOL_ADV_12_20"
    const val VOL_FRACTIONAL = "VOL_FRACTIONAL"
    const val LOAD_STRENGTH = "LOAD_STRENGTH"
    const val LOAD_HYPERTROPHY = "LOAD_HYPERTROPHY"
    const val POWER_VELOCITY = "POWER_VELOCITY"
    const val RIR_NOT_FAILURE = "RIR_NOT_FAILURE"
    const val REST_60_90 = "REST_60_90"
    const val MACHINES_EQUAL = "MACHINES_EQUAL"
    const val PERIODIZATION_SIMPLE = "PERIODIZATION_SIMPLE"
    const val PROGRESSION_2_10 = "PROGRESSION_2_10"
    const val DELOAD_4_8 = "DELOAD_4_8"
    const val BEGINNER_SIMPLE = "BEGINNER_SIMPLE"
    const val SCREENING_PARQ = "SCREENING_PARQ"
    const val E1RM_ESTIMATE = "E1RM_ESTIMATE"
    const val READINESS_SLEEP = "READINESS_SLEEP"
    const val READINESS_HRV = "READINESS_HRV"

    val rules: List<EvidenceRule> = listOf(
        EvidenceRule(HEALTH_MIN_2D, "Fuerza al menos 2 días por semana con los grandes grupos musculares.", HIGH, WHO_2020, WHO_URL),
        EvidenceRule(CARDIO_150, "150–300 min/semana de actividad aeróbica moderada o 75–150 min vigorosa.", HIGH, WHO_2020, WHO_URL),
        EvidenceRule(OLDER_BALANCE, "Mayores de 65: añadir equilibrio y fuerza funcional 3 o más días por semana.", HIGH, WHO_2020, WHO_URL),
        EvidenceRule(FREQ_2X, "Entrenar cada grupo muscular mayor al menos 2 veces por semana.", HIGH, ACSM_2026, ACSM_URL),
        EvidenceRule(VOL_START_10, "Empezar con ~10 series semanales por músculo; más volumen produce más hipertrofia (dosis-respuesta).", HIGH, "$ACSM_2026; Schoenfeld et al. 2017", "https://pubmed.ncbi.nlm.nih.gov/27433992/"),
        EvidenceRule(VOL_ADV_12_20, "Avanzados: 12–20 series semanales por músculo, con rendimientos decrecientes por encima.", MODERATE, "Revisión de hard sets (PMC8884877); Pelland et al. 2024", "https://pmc.ncbi.nlm.nih.gov/articles/PMC8884877"),
        EvidenceRule(VOL_FRACTIONAL, "Las series indirectas cuentan como 0,5 para el músculo secundario.", MODERATE, "Pelland et al. 2024 (preprint)", "https://sportrxiv.org/index.php/server/preprint/view/460"),
        EvidenceRule(LOAD_STRENGTH, "Para fuerza: cargas ≥ ~80 % 1RM, 2–3 series por ejercicio, 1–6 repeticiones.", HIGH, ACSM_2026, ACSM_URL),
        EvidenceRule(LOAD_HYPERTROPHY, "La hipertrofia es similar entre ~30–85 % 1RM si se entrena cerca del fallo; por defecto 6–15 repeticiones.", HIGH, "$ACSM_2026; Schoenfeld et al. 2017", ACSM_URL),
        EvidenceRule(POWER_VELOCITY, "Para potencia: 30–70 % 1RM levantando a máxima velocidad.", MODERATE, ACSM_2026, ACSM_URL),
        EvidenceRule(RIR_NOT_FAILURE, "No es necesario llegar al fallo; dejar 1–3 repeticiones en reserva (RIR).", MODERATE, ACSM_2026, ACSM_URL),
        EvidenceRule(REST_60_90, "Descansar más de 60 s aporta un pequeño beneficio; sin diferencia clara por encima de 90 s.", MODERATE, "Singer et al. 2024", "https://pubmed.ncbi.nlm.nih.gov/39205815/"),
        EvidenceRule(MACHINES_EQUAL, "Máquinas y peso libre producen resultados similares en el adulto promedio.", MODERATE, ACSM_2026, ACSM_URL),
        EvidenceRule(PERIODIZATION_SIMPLE, "La periodización compleja no mejora de forma consistente los resultados; prima la constancia.", MODERATE, ACSM_2026, ACSM_URL),
        EvidenceRule(PROGRESSION_2_10, "Aumentar la carga ~2–10 % al completar el rango de repeticiones (doble progresión).", MODERATE, "ACSM 2009; NSCA Essentials of Strength Training and Conditioning"),
        EvidenceRule(DELOAD_4_8, "Ante estancamiento o fatiga, una semana de descarga (menos series y algo menos de carga) ayuda a recuperarse; cada 4–8 semanas es lo habitual. No mejora la hipertrofia y puede frenar un poco la fuerza.", LOW, "Bell et al. 2023, consenso Delphi (Sports Med Open, 2023); Coleman et al. 2024, ensayo aleatorizado (PeerJ 12:e16777)", "https://pmc.ncbi.nlm.nih.gov/articles/PMC10511399/"),
        EvidenceRule(BEGINNER_SIMPLE, "Lo más importante es pasar de no entrenar a entrenar: programas simples de cuerpo completo.", HIGH, ACSM_2026, ACSM_URL),
        EvidenceRule(SCREENING_PARQ, "Antes de empezar, un cribado tipo PAR-Q+: si hay alguna respuesta positiva, consultar a un profesional de la salud y empezar con intensidad baja.", MODERATE, "PAR-Q+ Collaboration (Warburton et al. 2011); Riebe et al. 2015, ACSM Preparticipation Screening (Med Sci Sports Exerc 47:2473)", "https://eparmedx.com/"),
        EvidenceRule(E1RM_ESTIMATE, "El 1RM estimado con fórmulas como la de Epley es una aproximación útil hasta ~10 repeticiones; con más, pierde precisión.", MODERATE, "Epley 1985; LeSuer et al. 1997, J Strength Cond Res 11(4):211–213"),
        EvidenceRule(READINESS_SLEEP, "Dormir poco empeora el rendimiento: poco en fuerza máxima (~3 % tras una mala noche) y más en series largas. Los adultos deberían dormir 7 h o más.", MODERATE, "Craven et al. 2022, metaanálisis de 69 estudios (Sports Med, 2022); Watson et al. 2015, consenso AASM/SRS", "https://pmc.ncbi.nlm.nih.gov/articles/PMC9584849/"),
        EvidenceRule(READINESS_HRV, "Una VFC por debajo de tu rango habitual o un pulso en reposo más alto pueden indicar fatiga; usarlos para ajustar el entrenamiento de fuerza tiene evidencia limitada.", LOW, "Revisión narrativa sobre VFC en fuerza y acondicionamiento, 2024", "https://pmc.ncbi.nlm.nih.gov/articles/PMC11204851/"),
    )

    private val byCode = rules.associateBy { it.code }

    fun get(code: String): EvidenceRule =
        byCode[code] ?: error("Regla de evidencia desconocida: $code")

    /**
     * Reglas para el botón "¿Por qué?": sin repetir, de más a menos evidencia, ignorando códigos
     * desconocidos (p. ej. llegados del servidor desde una versión más nueva de la app).
     */
    fun rulesFor(codes: Collection<String>): List<EvidenceRule> =
        codes.distinct().mapNotNull { byCode[it] }.sortedBy { it.level.ordinal }

    /** Qué significa cada nivel, en lenguaje llano (política de evidencia, PLAN.md §2.2). */
    fun levelExplanationEs(level: EvidenceLevel): String = when (level) {
        EvidenceLevel.HIGH -> "Evidencia alta: guías oficiales (OMS, ACSM) o metaanálisis con resultados consistentes."
        EvidenceLevel.MODERATE -> "Evidencia moderada: varios estudios la apoyan, pero con matices o resultados no del todo uniformes."
        EvidenceLevel.LOW -> "Evidencia baja: práctica común o consenso de entrenadores, sin estudios sólidos que la confirmen."
    }
}
