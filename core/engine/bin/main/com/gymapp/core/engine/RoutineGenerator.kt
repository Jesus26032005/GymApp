package com.gymapp.core.engine

import com.gymapp.core.engine.library.BaseExerciseLibrary
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.BodyArea
import com.gymapp.core.model.Equipment
import com.gymapp.core.model.Exercise
import com.gymapp.core.model.Experience
import com.gymapp.core.model.Goal
import com.gymapp.core.model.Mechanic
import com.gymapp.core.model.MuscleGroup
import kotlin.math.max
import kotlin.math.ceil

/** Respuestas del cuestionario (PLAN.md §3.1). */
data class RoutineRequest(
    val goal: Goal,
    val experience: Experience,
    val daysPerWeek: Int,
    val minutesPerSession: Int = 60,
    val equipment: Set<Equipment> = Equipment.entries.toSet(),
    val injuries: Set<BodyArea> = emptySet(),
    val age: Int? = null,
    /** Alguna respuesta positiva en el PAR-Q+: intensidad baja y aviso médico. */
    val parqPositive: Boolean = false,
    val excludedExerciseIds: Set<String> = emptySet(),
) {
    init {
        require(minutesPerSession in MIN_MINUTES..MAX_MINUTES) { "Minutos por sesión fuera de rango: $minutesPerSession" }
    }

    companion object {
        const val MIN_MINUTES = 20
        const val MAX_MINUTES = 180
    }
}

data class PrescribedExercise(val exercise: Exercise, val sets: Int, val prescription: Prescription)

data class GeneratedDay(val template: DayTemplate, val exercises: List<PrescribedExercise>) {
    val estimatedMinutes: Int get() = RoutineGenerator.estimateMinutes(exercises)
}

/** Nota para el usuario con la regla que la respalda (botón "¿Por qué?"). */
data class RoutineNote(val textEs: String, val ruleCode: String?)

data class GeneratedRoutine(
    val request: RoutineRequest,
    val split: Split,
    val days: List<GeneratedDay>,
    val volumeTarget: VolumeTarget,
    /** Series semanales objetivo por músculo mayor (dentro de [volumeTarget]). */
    val targetSets: Int,
    /** Por debajo de este volumen semanal se muestra un aviso. */
    val minimumSets: Int,
    val weeklySets: Map<MuscleGroup, Double>,
    /** Días por semana en que cada músculo recibe ≥ [RoutineGenerator.MIN_SETS_TO_COUNT_DAY] series. */
    val frequency: Map<MuscleGroup, Int>,
    val ruleCodes: List<String>,
    val notes: List<RoutineNote>,
    val warnings: List<String>,
)

/**
 * Generador de rutinas basado en reglas (PLAN.md §3.2). Es determinista: las mismas
 * respuestas producen la misma rutina, lo que permite probarlo y explicarlo.
 */
object RoutineGenerator {

    const val WARMUP_MINUTES = 5
    const val MIN_SETS = 2
    const val MIN_SETS_TO_COUNT_DAY = 2.0
    const val MIN_SETS_STRENGTH = 6
    private const val TIMED_WORK_SECONDS = 45

    private class Draft(val exercise: Exercise, var sets: Int, val prescription: Prescription)

    fun generate(request: RoutineRequest, library: List<Exercise> = BaseExerciseLibrary.all): GeneratedRoutine {
        val split = SplitSelector.select(request.daysPerWeek)
        val volumeTarget = VolumeTargets.forExperience(request.experience)
        val lowIntensity = request.parqPositive
        val range = volumeTarget.weeklySets
        val strengthGoal = request.goal == Goal.STRENGTH || request.goal == Goal.POWER
        // Hipertrofia / pérdida de grasa: centro del rango (dosis-respuesta, VOL_START_10).
        // Salud y fuerza: ~10 series bastan; la fuerza prioriza la carga (LOAD_STRENGTH: 2–3 series por ejercicio).
        val targetSets = when {
            strengthGoal || request.goal == Goal.HEALTH -> minOf(range.first, 10)
            lowIntensity -> range.first
            else -> (range.first + range.last + 1) / 2
        }
        // Mínimo por debajo del cual se avisa. Fuerza: 2 sesiones × 3 series por músculo.
        val minimumSets = when {
            strengthGoal -> MIN_SETS_STRENGTH
            request.goal == Goal.HEALTH -> minOf(range.first, 10)
            else -> range.first
        }
        val warnings = mutableListOf<String>()

        // ---- 1. Filtrar por equipo, lesiones y vetos ----
        val available = request.equipment + Equipment.BODYWEIGHT
        val pool = library.filter { ex ->
            ex.equipment.all { it in available } &&
                ex.contraindications.none { it in request.injuries } &&
                ex.id !in request.excludedExerciseIds
        }
        val targetSkill = when (request.experience) {
            Experience.NONE, Experience.BEGINNER -> 1
            Experience.INTERMEDIATE -> 2
            Experience.ADVANCED -> 3
        }
        // Principiantes y PAR-Q+ positivo: nada de levantamientos técnicos (BEGINNER_SIMPLE)
        val maxSkill = if (targetSkill == 1 || lowIntensity) 2 else 3

        // ---- 2. Elegir ejercicios por huecos (compuestos primero) ----
        val usedInWeek = mutableMapOf<String, Int>()
        val drafts: List<MutableList<Draft>> = split.days.map { day ->
            val chosen = mutableListOf<Exercise>()
            for (slot in DayBlueprints.slots(day.kind, day.variant)) {
                val ex = pick(slot, pool, chosen, usedInWeek, targetSkill, maxSkill) ?: continue
                chosen += ex
                usedInWeek[ex.id] = (usedInWeek[ex.id] ?: 0) + 1
            }
            chosen.sortedBy { it.mechanic != Mechanic.COMPOUND }
                .map { ex ->
                    Draft(ex, if (ex.mechanic == Mechanic.COMPOUND) 3 else MIN_SETS, prescriptionFor(ex, request, lowIntensity))
                }
                .toMutableList()
        }
        val all = drafts.flatten()
        val majors = MuscleGroup.entries.filter { it.major }

        fun maxSets(d: Draft): Int = when {
            d.exercise.mechanic == Mechanic.ISOLATION -> 4
            // Fuerza/potencia: 2–3 series por ejercicio (LOAD_STRENGTH); PAR-Q+: sin subir volumen
            lowIntensity || request.goal == Goal.STRENGTH || request.goal == Goal.POWER -> 3
            else -> 5
        }

        // ---- 3. Ajustar volumen: techo de 20 series y objetivo por músculo mayor ----
        trimOverCap(all)
        var guard = 0
        while (guard++ < 500) {
            val totals = weeklySets(all)
            val needy = majors
                .filter { targetSets - totals.getValue(it) >= 0.5 }
                .sortedByDescending { targetSets - totals.getValue(it) }
            val candidate = needy.firstNotNullOfOrNull { m ->
                all.filter { m in it.exercise.primaryMuscles && it.sets < maxSets(it) && fitsUnderCap(it, totals) }
                    .minWithOrNull(compareBy<Draft>({ it.sets }, { it.exercise.mechanic != Mechanic.COMPOUND }))
            } ?: break
            candidate.sets++
        }

        // ---- 4. Ajustar al tiempo disponible ----
        var trimmedForTime = false
        for ((index, day) in drafts.withIndex()) {
            if (estimateMinutes(day.map { it.toPrescribed() }) > request.minutesPerSession) trimmedForTime = true
            var steps = 0
            while (estimateMinutes(day.map { it.toPrescribed() }) > request.minutesPerSession && steps++ < 100) {
                // Orden: series por encima de 3 → series extra de aislamiento → ejercicios de aislamiento
                // → series extra de compuestos → último ejercicio (dejando al menos 3)
                val isolation = day.filter { it.exercise.mechanic == Mechanic.ISOLATION }
                day.filter { it.sets > 3 }.maxByOrNull { it.sets }?.also { it.sets-- }
                    ?: isolation.filter { it.sets > MIN_SETS }.maxByOrNull { it.sets }?.also { it.sets-- }
                    ?: isolation.lastOrNull()?.also { day.remove(it) }
                    ?: day.filter { it.sets > MIN_SETS }.maxByOrNull { it.sets }?.also { it.sets-- }
                    ?: day.takeIf { it.size > 3 }?.removeAt(day.lastIndex)
                    ?: break
            }
            val minutes = estimateMinutes(day.map { it.toPrescribed() })
            if (minutes > request.minutesPerSession) {
                warnings += "${split.days[index].name}: dura unos $minutes min aunque se redujo al mínimo. " +
                    "Prueba con superseries antagonistas o más minutos por sesión."
            }
        }

        // ---- 5. Mayores de 65: equilibrio cada día (OLDER_BALANCE) ----
        val older = (request.age ?: 0) >= 65
        if (older && BodyArea.ANKLE !in request.injuries) {
            val balance = BaseExerciseLibrary.balance
            drafts.forEach { it += Draft(balance, MIN_SETS, prescriptionFor(balance, request, lowIntensity).copy(ruleCodes = listOf(EvidenceCatalog.OLDER_BALANCE))) }
        }

        // ---- 6. Validar y explicar ----
        val days = split.days.zip(drafts) { template, list -> GeneratedDay(template, list.map { it.toPrescribed() }) }
        val finalDrafts = drafts.flatten()
        val totals = weeklySets(finalDrafts)
        val frequency = MuscleGroup.entries.associateWith { m ->
            drafts.count { day -> (weeklySets(day)[m] ?: 0.0) >= MIN_SETS_TO_COUNT_DAY }
        }

        val shortVolume = majors.filter { totals.getValue(it) < minimumSets }
        if (shortVolume.isNotEmpty()) {
            val names = shortVolume.joinToString { it.nameEs }
            val reason = when {
                trimmedForTime -> "no cabe en los minutos por sesión elegidos"
                pool.size < library.size / 2 -> "con tu equipo y tus lesiones hay pocos ejercicios"
                else -> "con ${request.daysPerWeek} días por semana; añade un día si puedes"
            }
            warnings += "No se alcanza el mínimo de $minimumSets series semanales en: $names ($reason)."
        }
        val lowFrequency = majors.filter { frequency.getValue(it) < 2 }
        if (lowFrequency.isNotEmpty()) {
            warnings += "Se entrenan menos de 2 veces por semana: ${lowFrequency.joinToString { it.nameEs }}."
        }
        val overCap = MuscleGroup.entries.filter { totals.getValue(it) > VolumeTargets.WEEKLY_CAP }
        if (overCap.isNotEmpty()) {
            warnings += "Más de ${VolumeTargets.WEEKLY_CAP} series semanales en: ${overCap.joinToString { it.nameEs }} (rendimientos decrecientes)."
        }

        val notes = buildList {
            if (lowIntensity) {
                add(RoutineNote("Respondiste «sí» en el PAR-Q+: consulta a un profesional de la salud antes de subir la intensidad. Esta rutina usa cargas ligeras.", EvidenceCatalog.SCREENING_PARQ))
            }
            add(RoutineNote("Semana 1: usa una carga conservadora (RIR 3–4) y la app la calibrará con lo que registres.", EvidenceCatalog.RIR_NOT_FAILURE))
            add(RoutineNote("Cuando completes el tope del rango de repeticiones con el RIR indicado, sube la carga: 2–5 % en tren superior, 5–10 % en tren inferior.", EvidenceCatalog.PROGRESSION_2_10))
            add(RoutineNote("Práctica común (evidencia baja): una semana de descarga cada 4–8 semanas o si te estancas.", EvidenceCatalog.DELOAD_4_8))
            add(RoutineNote("Mantén la rutina varias semanas: la constancia importa más que cambiarla a menudo.", EvidenceCatalog.PERIODIZATION_SIMPLE))
            add(RoutineNote("Máquinas y peso libre funcionan igual de bien; los ejercicios se eligieron según tu equipo.", EvidenceCatalog.MACHINES_EQUAL))
            add(
                RoutineNote(
                    if (request.goal == Goal.FAT_LOSS) {
                        "Para perder grasa, combina la fuerza con 150–300 min/semana de cardio moderado y un déficit calórico moderado."
                    } else {
                        "Complementa con 150–300 min/semana de actividad aeróbica moderada (OMS)."
                    },
                    EvidenceCatalog.CARDIO_150,
                ),
            )
            if (older) add(RoutineNote("Mayores de 65: se añadió equilibrio en cada sesión; procura hacerlo 3 o más días por semana.", EvidenceCatalog.OLDER_BALANCE))
        }

        val ruleCodes = (
            split.ruleCodes +
                volumeTarget.ruleCode +
                EvidenceCatalog.VOL_FRACTIONAL +
                finalDrafts.flatMap { it.prescription.ruleCodes } +
                notes.mapNotNull { it.ruleCode }
            ).distinct()

        return GeneratedRoutine(
            request = request,
            split = split,
            days = days,
            volumeTarget = volumeTarget,
            targetSets = targetSets,
            minimumSets = minimumSets,
            weeklySets = totals,
            frequency = frequency,
            ruleCodes = ruleCodes,
            notes = notes,
            warnings = warnings,
        )
    }

    /** Duración ≈ calentamiento + Σ series × (trabajo + descanso). */
    fun estimateMinutes(exercises: List<PrescribedExercise>): Int {
        val seconds = exercises.sumOf { it.sets * (it.prescription.workSeconds + it.prescription.restSeconds) }
        return WARMUP_MINUTES + ceil(seconds / 60.0).toInt()
    }

    // ---------- Internos ----------

    private fun Draft.toPrescribed() = PrescribedExercise(exercise, sets, prescription)

    private fun prescriptionFor(ex: Exercise, request: RoutineRequest, lowIntensity: Boolean): Prescription {
        val p = Prescriptions.forExercise(request.goal, ex.mechanic, request.experience, lowIntensity)
        return if (ex.timed) {
            p.copy(reps = 20..45, workSeconds = TIMED_WORK_SECONDS, loadNoteEs = "Segundos por serie, con buena técnica.")
        } else {
            p
        }
    }

    private fun pick(
        slot: Slot,
        pool: List<Exercise>,
        chosenToday: List<Exercise>,
        usedInWeek: Map<String, Int>,
        targetSkill: Int,
        maxSkill: Int,
    ): Exercise? {
        val base = pool.filter { ex -> slot.muscle in ex.primaryMuscles && ex.skill <= maxSkill && ex !in chosenToday }
        // Si falta el patrón pedido (p. ej. tirón vertical sin barra ni polea), se acepta otro del mismo músculo
        val candidates = base.filter { slot.pattern == null || it.pattern == slot.pattern }
            .ifEmpty { base.filter { it.mechanic == slot.mechanic } }
            .ifEmpty { base }
        return candidates.minWithOrNull(
            compareBy<Exercise>(
                { ex ->
                    (if (ex.mechanic != slot.mechanic) 2.0 else 0.0) +
                        // más técnica de la cuenta penaliza el doble que quedarse corto
                        max(0, ex.skill - targetSkill) + 0.5 * max(0, targetSkill - ex.skill) +
                        0.75 * (usedInWeek[ex.id] ?: 0) + // variar entre días del mismo tipo
                        loadabilityPenalty(ex)
                },
                { it.id },
            ),
        )
    }

    /**
     * Desempate a favor de lo que permite subir la carga de forma fina (doble progresión, PROGRESSION_2_10):
     * bandas y peso corporal solo se eligen si no hay otra opción equivalente.
     */
    private fun loadabilityPenalty(ex: Exercise): Double = when {
        Equipment.BANDS in ex.equipment -> 1.0
        ex.equipment == setOf(Equipment.BODYWEIGHT) -> 0.75
        else -> 0.0
    }

    private fun weeklySets(drafts: List<Draft>): Map<MuscleGroup, Double> =
        FractionalVolume.weeklySetsByMuscle(drafts.map { PlannedExercise(it.exercise, it.sets) })

    private fun fitsUnderCap(d: Draft, totals: Map<MuscleGroup, Double>): Boolean {
        val cap = VolumeTargets.WEEKLY_CAP.toDouble()
        return d.exercise.primaryMuscles.all { totals.getValue(it) + FractionalVolume.PRIMARY_WEIGHT <= cap } &&
            (d.exercise.secondaryMuscles - d.exercise.primaryMuscles).all { totals.getValue(it) + FractionalVolume.SECONDARY_WEIGHT <= cap }
    }

    private fun trimOverCap(all: List<Draft>) {
        var guard = 0
        while (guard++ < 500) {
            val totals = weeklySets(all)
            val over = MuscleGroup.entries.firstOrNull { totals.getValue(it) > VolumeTargets.WEEKLY_CAP } ?: return
            val victim = all
                .filter { (over in it.exercise.primaryMuscles || over in it.exercise.secondaryMuscles) && it.sets > MIN_SETS }
                .maxWithOrNull(compareBy<Draft>({ over in it.exercise.primaryMuscles }, { it.sets }))
                ?: return
            victim.sets--
        }
    }
}
