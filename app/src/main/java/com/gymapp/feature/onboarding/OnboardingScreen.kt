package com.gymapp.feature.onboarding

import com.gymapp.core.designsystem.component.GymChipKind
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import com.gymapp.feature.common.WhyButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.db.ProfileEntity
import com.gymapp.core.data.repository.OnboardingStep
import com.gymapp.core.designsystem.component.GymButton
import com.gymapp.core.designsystem.component.GymButtonVariant
import com.gymapp.core.designsystem.component.GymChip
import com.gymapp.core.designsystem.component.EvidenceBadge
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.engine.RoutineGenerator
import com.gymapp.core.engine.screening.HealthScreening
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.feature.common.PreferencesForm
import com.gymapp.feature.common.Question
import com.gymapp.feature.common.rememberPreferencesState
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Year

private enum class Page { WELCOME, SCREENING, RESULT, QUESTIONNAIRE }

/**
 * Onboarding (PLAN.md §2.3 y §3.1): aviso médico y edad → cribado PAR-Q+ → resultado →
 * cuestionario de objetivos → primera rutina generada y guardada.
 * [start] permite repetir solo el cribado (cada 12 meses o si cambia la salud).
 */
@Composable
fun OnboardingScreen(
    container: DataContainer,
    profile: ProfileEntity?,
    start: OnboardingStep,
    onFinished: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var page by rememberSaveable {
        mutableStateOf(
            when (start) {
                OnboardingStep.WELCOME -> Page.WELCOME
                OnboardingStep.SCREENING -> Page.SCREENING
                else -> Page.QUESTIONNAIRE
            },
        )
    }
    var displayName by rememberSaveable { mutableStateOf(profile?.displayName ?: "") }
    var birthYearText by rememberSaveable { mutableStateOf(profile?.birthYear?.toString() ?: "") }
    var answers by rememberSaveable { mutableStateOf(mapOf<String, Boolean>()) }
    var result by remember { mutableStateOf<HealthScreening.Result?>(null) }
    var unitSystem by rememberSaveable { mutableStateOf(profile?.unitSystem ?: "metric") }
    var busy by remember { mutableStateOf(false) }
    val prefs = rememberPreferencesState(null)
    val currentYear = Year.now().value
    val birthYear = birthYearText.toIntOrNull()?.takeIf { it in 1900..currentYear }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        when (page) {
            Page.WELCOME -> {
                var accepted by rememberSaveable { mutableStateOf(false) }
                Title("Te damos la bienvenida", "Antes de crear tu rutina necesitamos unos datos y comprobar que puedes entrenar con seguridad.")
                OutlinedTextField(
                    value = displayName, onValueChange = { displayName = it.take(40) },
                    label = { Text("Cómo quieres que te llamemos (opcional)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = birthYearText, onValueChange = { birthYearText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Año de nacimiento") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = { Text("Activa las recomendaciones para mayores de 65 y la edad mínima de ${HealthScreening.MIN_AGE} años.") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().toggleable(value = accepted, role = Role.Checkbox, onValueChange = { accepted = it }),
                ) {
                    Checkbox(checked = accepted, onCheckedChange = null)
                    Text(
                        "Entiendo que GymApp no sustituye el consejo médico ni de un profesional del ejercicio.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                GymButton(
                    "Continuar", onClick = { page = Page.SCREENING },
                    enabled = accepted && birthYear != null, modifier = Modifier.fillMaxWidth(),
                )
            }

            Page.SCREENING -> {
                Title(
                    "Cuestionario de salud",
                    "Basado en el PAR-Q+. Tus respuestas no se guardan: solo si hace falta un aviso médico.",
                )
                if (birthYear == null) {
                    OutlinedTextField(
                        value = birthYearText, onValueChange = { birthYearText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Año de nacimiento") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                HealthScreening.questions.forEachIndexed { i, q ->
                    Question("${i + 1} de ${HealthScreening.questions.size}") {
                        Text(q.textEs, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                        GymChip("No", answers[q.id] == false, { answers = answers + (q.id to false) }, kind = GymChipKind.Radio)
                        GymChip("Sí", answers[q.id] == true, { answers = answers + (q.id to true) }, kind = GymChipKind.Radio)
                    }
                }
                GymButton(
                    "Ver resultado",
                    enabled = birthYear != null && HealthScreening.questions.all { it.id in answers },
                    onClick = {
                        result = HealthScreening.evaluate(answers, HealthScreening.ageIn(currentYear, birthYear!!))
                        page = Page.RESULT
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Page.RESULT -> {
                val rule = EvidenceCatalog.get(EvidenceCatalog.SCREENING_PARQ)
                when (val r = result) {
                    HealthScreening.Result.TooYoung -> {
                        Title("Aún no", "GymApp es para personas de ${HealthScreening.MIN_AGE} años o más. Pide a un profesional del deporte un plan adaptado a tu edad.")
                        GymButton("Volver", onClick = { page = Page.WELCOME }, variant = GymButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
                    }
                    is HealthScreening.Result.SeeProfessional, HealthScreening.Result.Clear, null -> {
                        val flagged = r is HealthScreening.Result.SeeProfessional
                        if (flagged) {
                            Title(
                                "Consulta a un profesional",
                                "Respondiste «sí» a alguna pregunta. Antes de aumentar la intensidad, habla con tu médico o con un profesional " +
                                    "del ejercicio cualificado. Mientras tanto, tu rutina usará cargas ligeras y lejos del fallo.",
                            )
                        } else {
                            Title("Todo listo", "Puedes empezar. Hazlo de forma progresiva y repite este cuestionario si cambia tu salud.")
                        }
                        if (HealthScreening.ageIn(currentYear, birthYear ?: currentYear) < HealthScreening.ADULT_AGE) {
                            Text(
                                "Eres menor de edad: entrena con la supervisión de un adulto o de un profesional.",
                                style = MaterialTheme.typography.bodyMedium, color = GymTheme.extended.warning,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                            EvidenceBadge(rule.level)
                            Text(rule.citation, style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.textTertiary, modifier = Modifier.weight(1f))
                            WhyButton(listOf(rule.code), about = "Por qué este cuestionario antes de empezar")
                        }
                        GymButton(
                            if (start == OnboardingStep.SCREENING && profile?.goal != null) "Guardar" else "Continuar",
                            enabled = !busy,
                            onClick = {
                                busy = true
                                scope.launch {
                                    container.profile.saveScreening(flagged, birthYear!!)
                                    busy = false
                                    // Repetición del cribado con el resto del perfil ya completo: terminar aquí
                                    if (start == OnboardingStep.SCREENING && profile?.goal != null) onFinished() else page = Page.QUESTIONNAIRE
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Page.QUESTIONNAIRE -> {
                Title("Tu objetivo", "Con esto se genera tu primera rutina. Podrás cambiarlo cuando quieras.")
                PreferencesForm(prefs)
                Question("Unidades") {
                    GymChip("kg", unitSystem == "metric", { unitSystem = "metric" }, kind = GymChipKind.Radio, description = "Kilos")
                    GymChip("lb", unitSystem == "imperial", { unitSystem = "imperial" }, kind = GymChipKind.Radio, description = "Libras")
                }
                GymButton(
                    if (busy) "Generando…" else "Crear mi rutina",
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val age = birthYear?.let { HealthScreening.ageIn(currentYear, it) } ?: profile?.birthYear?.let { HealthScreening.ageIn(currentYear, it) }
                            val request = prefs.toRequest(age, parqPositive = profile?.parqFlagged ?: false)
                            // Sin cancelación a medias: perfil y rutina se guardan juntos aunque cambie la pantalla
                            withContext(NonCancellable) {
                                container.profile.savePreferences(request, displayName, unitSystem)
                                container.routines.saveGenerated(RoutineGenerator.generate(request))
                            }
                            busy = false
                            onFinished()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun Title(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
