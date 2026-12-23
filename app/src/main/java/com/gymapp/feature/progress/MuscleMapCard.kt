package com.gymapp.feature.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.designsystem.theme.GymTokens
import com.gymapp.core.engine.stats.MuscleLevel
import com.gymapp.core.engine.stats.MuscleMap
import com.gymapp.core.engine.stats.MuscleWeek
import com.gymapp.core.model.MuscleGroup
import com.gymapp.feature.common.WhyButton

/** Una zona del dibujo, en unidades de una figura de 100 × 210. */
private data class Zone(val muscle: MuscleGroup, val rect: Rect, val oval: Boolean)

private fun oval(m: MuscleGroup, cx: Float, cy: Float, rx: Float, ry: Float) = Zone(m, Rect(cx - rx, cy - ry, cx + rx, cy + ry), true)
private fun box(m: MuscleGroup, l: Float, t: Float, r: Float, b: Float) = Zone(m, Rect(l, t, r, b), false)

private val FRONT = listOf(
    oval(MuscleGroup.SHOULDERS, 27f, 43f, 9f, 8f), oval(MuscleGroup.SHOULDERS, 73f, 43f, 9f, 8f),
    box(MuscleGroup.CHEST, 36f, 37f, 49.2f, 57f), box(MuscleGroup.CHEST, 50.8f, 37f, 64f, 57f),
    oval(MuscleGroup.BICEPS, 22f, 64f, 5f, 11f), oval(MuscleGroup.BICEPS, 78f, 64f, 5f, 11f),
    oval(MuscleGroup.FOREARMS, 18f, 90f, 4.5f, 12f), oval(MuscleGroup.FOREARMS, 82f, 90f, 4.5f, 12f),
    box(MuscleGroup.ABS, 40f, 60f, 60f, 97f),
    oval(MuscleGroup.QUADS, 40.5f, 132f, 8f, 23f), oval(MuscleGroup.QUADS, 59.5f, 132f, 8f, 23f),
)

private val BACK = listOf(
    oval(MuscleGroup.SHOULDERS, 27f, 43f, 9f, 8f), oval(MuscleGroup.SHOULDERS, 73f, 43f, 9f, 8f),
    box(MuscleGroup.BACK, 35f, 36f, 65f, 88f),
    oval(MuscleGroup.TRICEPS, 22f, 64f, 5f, 11f), oval(MuscleGroup.TRICEPS, 78f, 64f, 5f, 11f),
    oval(MuscleGroup.FOREARMS, 18f, 90f, 4.5f, 12f), oval(MuscleGroup.FOREARMS, 82f, 90f, 4.5f, 12f),
    oval(MuscleGroup.GLUTES, 41f, 110f, 9f, 9f), oval(MuscleGroup.GLUTES, 59f, 110f, 9f, 9f),
    oval(MuscleGroup.HAMSTRINGS, 40.5f, 140f, 7.5f, 18f), oval(MuscleGroup.HAMSTRINGS, 59.5f, 140f, 7.5f, 18f),
    oval(MuscleGroup.CALVES, 40.5f, 178f, 6f, 13f), oval(MuscleGroup.CALVES, 59.5f, 178f, 6f, 13f),
)

private const val FIG_W = 100f
private const val FIG_H = 210f

@Composable
private fun levelColor(level: MuscleLevel): Color = when (level) {
    MuscleLevel.NONE -> GymTokens.Border
    MuscleLevel.BELOW_MINIMUM -> GymTheme.extended.warning
    MuscleLevel.ON_TRACK -> GymTheme.extended.evidence
    MuscleLevel.TARGET_MET -> MaterialTheme.colorScheme.primary
}

private fun levelName(level: MuscleLevel) = when (level) {
    MuscleLevel.NONE -> "sin series"
    MuscleLevel.BELOW_MINIMUM -> "por debajo del mínimo"
    MuscleLevel.ON_TRACK -> "en camino"
    MuscleLevel.TARGET_MET -> "objetivo cumplido"
}

/** Mapa de calor muscular de la semana (PLAN.md Fase 2). Toca un músculo para ver el detalle. */
@Composable
fun MuscleMapCard(week: List<MuscleWeek>) {
    val byMuscle = remember(week) { week.associateBy { it.muscle } }
    var selected by rememberSaveable { mutableStateOf<MuscleGroup?>(null) }
    val colors = MuscleLevel.entries.associateWith { levelColor(it) }
    val body = GymTokens.Surface2
    val outline = GymTokens.Text

    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mapa muscular", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            WhyButton(MuscleMap.ruleCodes, about = "Mapa muscular")
        }
        Text("Series de esta semana frente al objetivo de tu rutina. Toca un músculo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        val summary = week.joinToString(". ") { "${it.muscle.nameEs}: ${levelName(it.level)}, ${MuscleMap.describe(it)}" }
        Row(
            horizontalArrangement = Arrangement.spacedBy(GymSpacing.lg),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Mapa muscular de la semana. $summary" },
        ) {
            listOf("Delante" to FRONT, "Detrás" to BACK).forEach { (label, zones) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(FIG_W / FIG_H)
                            .pointerInput(zones) {
                                detectTapGestures { p ->
                                    val scale = size.width / FIG_W
                                    val u = Offset(p.x / scale, p.y / scale)
                                    val hit = zones.firstOrNull { it.rect.inflate(3f).contains(u) }?.muscle
                                    selected = if (hit == selected) null else hit
                                }
                            },
                    ) {
                        val s = size.width / FIG_W
                        drawSilhouette(s, body)
                        zones.forEach { z ->
                            val w = byMuscle[z.muscle]
                            val color = colors.getValue(w?.level ?: MuscleLevel.NONE)
                            drawZone(z, s, color)
                            if (z.muscle == selected) drawZone(z, s, outline, Stroke(width = 2.dp.toPx()))
                        }
                    }
                    Text(label, style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
                }
            }
        }

        // Leyenda
        Row(horizontalArrangement = Arrangement.spacedBy(GymSpacing.md), modifier = Modifier.fillMaxWidth()) {
            listOf(MuscleLevel.BELOW_MINIMUM, MuscleLevel.ON_TRACK, MuscleLevel.TARGET_MET).forEach { l ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GymSpacing.xs)) {
                    Box(Modifier.size(10.dp).background(colors.getValue(l), CircleShape))
                    Text(levelName(l).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        val detail = selected?.let { byMuscle[it] }
        if (detail != null) {
            Text(detail.muscle.nameEs, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(MuscleMap.describe(detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val rare = week.filter { it.belowFrequency }
            if (rare.isNotEmpty()) {
                Text(
                    "Menos de 2 sesiones esta semana: " + rare.joinToString { it.muscle.nameEs.lowercase() } + ". Repartir el volumen en 2 días o más da mejores resultados.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun DrawScope.drawZone(z: Zone, s: Float, color: Color, style: androidx.compose.ui.graphics.drawscope.DrawStyle = androidx.compose.ui.graphics.drawscope.Fill) {
    val topLeft = Offset(z.rect.left * s, z.rect.top * s)
    val size = Size(z.rect.width * s, z.rect.height * s)
    if (z.oval) drawOval(color, topLeft, size, style = style)
    else drawRoundRect(color, topLeft, size, CornerRadius(4f * s), style = style)
}

/** Silueta neutra: cabeza, tronco, brazos y piernas. */
private fun DrawScope.drawSilhouette(s: Float, color: Color) {
    fun rr(l: Float, t: Float, r: Float, b: Float, rad: Float) =
        drawRoundRect(color, Offset(l * s, t * s), Size((r - l) * s, (b - t) * s), CornerRadius(rad * s))
    drawCircle(color, radius = 10f * s, center = Offset(50f * s, 14f * s))
    rr(45f, 22f, 55f, 32f, 2f) // cuello
    rr(30f, 32f, 70f, 100f, 10f) // tronco
    rr(33f, 96f, 67f, 116f, 8f) // cadera
    rr(14f, 36f, 29f, 104f, 7f); rr(71f, 36f, 86f, 104f, 7f) // brazos
    rr(32f, 108f, 49.5f, 200f, 8f); rr(50.5f, 108f, 68f, 200f, 8f) // piernas
}
