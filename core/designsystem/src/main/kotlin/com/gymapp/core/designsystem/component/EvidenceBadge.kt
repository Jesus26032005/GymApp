package com.gymapp.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymapp.core.designsystem.theme.GymTokens
import com.gymapp.core.model.EvidenceLevel

/** Componente Figma `EvidenceBadge` (Nivel=Alta/Moderada/Baja). */
@Composable
fun EvidenceBadge(level: EvidenceLevel, modifier: Modifier = Modifier) {
    val color: Color = when (level) {
        EvidenceLevel.HIGH -> GymTokens.Teal
        EvidenceLevel.MODERATE -> GymTokens.Amber
        EvidenceLevel.LOW -> GymTokens.Text3
    }
    Row(
        modifier = modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .semantics { contentDescription = "Evidencia ${level.labelEs.lowercase()}" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Spacer(Modifier.size(6.dp).background(color, CircleShape))
        Spacer(Modifier.size(5.dp))
        Text(level.labelEs, style = MaterialTheme.typography.labelSmall, color = color)
    }
}
