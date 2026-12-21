package com.gymapp.core.engine

import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.Experience

data class VolumeTarget(val weeklySets: IntRange, val ruleCode: String)

/**
 * Series semanales objetivo por músculo según la experiencia (PLAN.md §3.2 paso 2).
 * Techo de 20 series: rendimientos decrecientes por encima (VOL_ADV_12_20).
 */
object VolumeTargets {
    const val WEEKLY_CAP = 20

    fun forExperience(experience: Experience): VolumeTarget = when (experience) {
        Experience.NONE, Experience.BEGINNER -> VolumeTarget(8..10, EvidenceCatalog.VOL_START_10)
        Experience.INTERMEDIATE -> VolumeTarget(10..14, EvidenceCatalog.VOL_START_10)
        Experience.ADVANCED -> VolumeTarget(14..WEEKLY_CAP, EvidenceCatalog.VOL_ADV_12_20)
    }
}
