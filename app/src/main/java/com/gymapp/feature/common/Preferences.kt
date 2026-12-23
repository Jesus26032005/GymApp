package com.gymapp.feature.common

import com.gymapp.core.designsystem.component.GymChipKind
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.gymapp.core.designsystem.component.GymChip
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.engine.RoutineRequest
import com.gymapp.core.engine.SplitSelector
import com.gymapp.core.engine.library.EquipmentPreset
import com.gymapp.core.model.BodyArea
import com.gymapp.core.model.Experience
import com.gymapp.core.model.Goal

internal val Goal.labelEs: String
    get() = when (this) {
        Goal.HEALTH -> "Salud general"
        Goal.HYPERTROPHY -> "Hipertrofia"
        Goal.STRENGTH -> "Fuerza"
        Goal.FAT_LOSS -> "Pérdida de grasa"
        Goal.POWER -> "Potencia/deporte"
    }

internal val Experience.labelEs: String
    get() = when (this) {
        Experience.NONE -> "Nunca entrené"
        Experience.BEGINNER -> "< 6 meses"
        Experience.INTERMEDIATE -> "6 meses–2 años"
        Experience.ADVANCED -> "> 2 años"
    }

internal val BodyArea.labelEs: String
    get() = when (this) {
        BodyArea.SHOULDER -> "Hombro"
        BodyArea.ELBOW -> "Codo"
        BodyArea.WRIST -> "Muñeca"
        BodyArea.LOWER_BACK -> "Lumbar"
        BodyArea.HIP -> "Cadera"
        BodyArea.KNEE -> "Rodilla"
        BodyArea.ANKLE -> "Tobillo"
    }

internal val MINUTE_OPTIONS = listOf(30, 45, 60, 75, 90)

/** Respuestas editables del cuestionario de objetivos (PLAN.md §3.1). */
class PreferencesState(initial: RoutineRequest?) {
    var goal by mutableStateOf(initial?.goal ?: Goal.HYPERTROPHY)
    var experience by mutableStateOf(initial?.experience ?: Experience.BEGINNER)
    var days by mutableIntStateOf(initial?.daysPerWeek ?: 3)
    var minutes by mutableIntStateOf(initial?.minutesPerSession ?: 60)
    var preset by mutableStateOf(
        initial?.let { r -> EquipmentPreset.entries.firstOrNull { it.equipment == r.equipment } } ?: EquipmentPreset.FULL_GYM,
    )
    var injuries by mutableStateOf(initial?.injuries ?: emptySet())

    fun toRequest(age: Int?, parqPositive: Boolean) = RoutineRequest(
        goal = goal,
        experience = experience,
        daysPerWeek = days,
        minutesPerSession = minutes,
        equipment = preset.equipment,
        injuries = injuries,
        age = age,
        parqPositive = parqPositive,
    )

    companion object {
        val Saver: Saver<PreferencesState, Any> = listSaver(
            save = { listOf(it.goal.name, it.experience.name, it.days, it.minutes, it.preset.name, it.injuries.joinToString(",") { a -> a.name }) },
            restore = { v ->
                PreferencesState(null).apply {
                    goal = Goal.valueOf(v[0] as String)
                    experience = Experience.valueOf(v[1] as String)
                    days = v[2] as Int
                    minutes = v[3] as Int
                    preset = EquipmentPreset.valueOf(v[4] as String)
                    injuries = (v[5] as String).split(",").filter { it.isNotEmpty() }.map { BodyArea.valueOf(it) }.toSet()
                }
            },
        )
    }
}

@Composable
fun rememberPreferencesState(initial: RoutineRequest?): PreferencesState =
    rememberSaveable(initial, saver = PreferencesState.Saver) { PreferencesState(initial) }

@Composable
fun PreferencesForm(state: PreferencesState) {
    Question("Objetivo") {
        Goal.entries.forEach { GymChip(it.labelEs, it == state.goal, { state.goal = it }, kind = GymChipKind.Radio) }
    }
    Question("Experiencia") {
        Experience.entries.forEach { GymChip(it.labelEs, it == state.experience, { state.experience = it }, kind = GymChipKind.Radio) }
    }
    Question("Días por semana") {
        (SplitSelector.MIN_DAYS..SplitSelector.MAX_DAYS).forEach { d -> GymChip("$d", d == state.days, { state.days = d }, kind = GymChipKind.Radio, description = "$d días") }
    }
    Question("Minutos por sesión") {
        MINUTE_OPTIONS.forEach { m -> GymChip("$m", m == state.minutes, { state.minutes = m }, kind = GymChipKind.Radio, description = "$m minutos") }
    }
    Question("Equipamiento") {
        EquipmentPreset.entries.forEach { GymChip(it.labelEs, it == state.preset, { state.preset = it }, kind = GymChipKind.Radio) }
    }
    Question("Lesiones o molestias") {
        BodyArea.entries.forEach { area ->
            GymChip(area.labelEs, area in state.injuries, {
                state.injuries = if (area in state.injuries) state.injuries - area else state.injuries + area
            })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Question(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(GymSpacing.sm),
        ) { content() }
    }
}
