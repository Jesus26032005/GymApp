package com.gymapp.core.engine.library

import com.gymapp.core.engine.RoutineRequest
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.BodyArea
import com.gymapp.core.model.Experience
import com.gymapp.core.model.Goal

/**
 * Plantilla: un punto de partida típico. No es una rutina fija, sino unas respuestas del cuestionario
 * que se pasan por el generador; así respeta igual las lesiones, la edad y el PAR-Q+ de cada persona.
 */
data class RoutineTemplate(
    val id: String,
    val nameEs: String,
    val descriptionEs: String,
    val goal: Goal,
    val experience: Experience,
    val daysPerWeek: Int,
    val minutesPerSession: Int,
    val preset: EquipmentPreset,
    val ruleCode: String,
) {
    fun toRequest(injuries: Set<BodyArea>, age: Int?, parqPositive: Boolean) = RoutineRequest(
        goal = goal,
        experience = experience,
        daysPerWeek = daysPerWeek,
        minutesPerSession = minutesPerSession,
        equipment = preset.equipment,
        injuries = injuries,
        age = age,
        parqPositive = parqPositive,
    )
}

object RoutineTemplates {
    val all: List<RoutineTemplate> = listOf(
        RoutineTemplate(
            "start_from_zero", "Empezar desde cero",
            "Tres sesiones sencillas de cuerpo completo, de unos 45 minutos. Lo importante es empezar y no dejarlo.",
            Goal.HEALTH, Experience.NONE, 3, 45, EquipmentPreset.FULL_GYM, EvidenceCatalog.BEGINNER_SIMPLE,
        ),
        RoutineTemplate(
            "no_equipment", "En casa sin material",
            "Tres días con tu peso corporal, para empezar sin gimnasio.",
            Goal.HEALTH, Experience.BEGINNER, 3, 45, EquipmentPreset.BODYWEIGHT_ONLY, EvidenceCatalog.HEALTH_MIN_2D,
        ),
        RoutineTemplate(
            "dumbbells_home", "En casa con mancuernas",
            "Cuerpo completo con mancuernas; las máquinas no son imprescindibles para progresar.",
            Goal.HYPERTROPHY, Experience.BEGINNER, 3, 45, EquipmentPreset.DUMBBELLS, EvidenceCatalog.MACHINES_EQUAL,
        ),
        RoutineTemplate(
            "full_body_3", "Cuerpo completo, 3 días",
            "Cada músculo dos o tres veces por semana; la opción más eficiente al empezar en el gimnasio.",
            Goal.HYPERTROPHY, Experience.BEGINNER, 3, 60, EquipmentPreset.FULL_GYM, EvidenceCatalog.FREQ_2X,
        ),
        RoutineTemplate(
            "upper_lower_4", "Torso / pierna, 4 días",
            "Más volumen repartido en cuatro sesiones, cada músculo dos veces por semana.",
            Goal.HYPERTROPHY, Experience.INTERMEDIATE, 4, 60, EquipmentPreset.FULL_GYM, EvidenceCatalog.VOL_START_10,
        ),
        RoutineTemplate(
            "strength_3", "Fuerza, 3 días",
            "Básicos con cargas altas y pocas repeticiones, descansos largos.",
            Goal.STRENGTH, Experience.INTERMEDIATE, 3, 75, EquipmentPreset.FULL_GYM, EvidenceCatalog.LOAD_STRENGTH,
        ),
        RoutineTemplate(
            "advanced_5", "Avanzado, 5 días",
            "Volumen alto (12–20 series por músculo) para quien ya lleva años entrenando.",
            Goal.HYPERTROPHY, Experience.ADVANCED, 5, 75, EquipmentPreset.FULL_GYM, EvidenceCatalog.VOL_ADV_12_20,
        ),
    )

    fun byId(id: String): RoutineTemplate? = all.firstOrNull { it.id == id }
}
