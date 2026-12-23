package com.gymapp.feature.about

import androidx.compose.ui.unit.dp
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme

/** Bloques del Markdown sencillo de docs/legal: títulos, párrafos y listas. */
internal sealed interface LegalBlock {
    data class Heading(val text: String, val level: Int) : LegalBlock
    data class Paragraph(val text: String) : LegalBlock
    data class Bullet(val text: String) : LegalBlock
}

internal fun parseLegal(markdown: String): List<LegalBlock> {
    val blocks = mutableListOf<LegalBlock>()
    val paragraph = StringBuilder()
    fun flush() {
        if (paragraph.isNotBlank()) blocks += LegalBlock.Paragraph(paragraph.toString().trim())
        paragraph.clear()
    }
    markdown.lines().forEach { raw ->
        val line = raw.trimEnd()
        when {
            line.isBlank() -> flush()
            line.startsWith("#") -> {
                flush()
                val level = line.takeWhile { it == '#' }.length
                blocks += LegalBlock.Heading(line.drop(level).trim(), level)
            }
            line.trimStart().startsWith("- ") -> {
                flush()
                blocks += LegalBlock.Bullet(line.trimStart().removePrefix("- ").trim())
            }
            else -> paragraph.append(if (paragraph.isEmpty()) line.trim() else " " + line.trim())
        }
    }
    flush()
    return blocks
}

/** **negrita** y *cursiva* → texto con estilo (sin mostrar los asteriscos). */
private fun styled(text: String) = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        val bold = text.startsWith("**", i)
        val marker = if (bold) "**" else if (text[i] == '*') "*" else null
        val end = marker?.let { text.indexOf(it, i + it.length) } ?: -1
        if (marker != null && end > i) {
            withStyle(if (bold) SpanStyle(fontWeight = FontWeight.Bold) else SpanStyle(fontWeight = FontWeight.Medium)) {
                append(text.substring(i + marker.length, end))
            }
            i = end + marker.length
        } else {
            append(text[i]); i++
        }
    }
}

private fun readAsset(context: Context, name: String): String =
    runCatching { context.assets.open(name).bufferedReader().use { it.readText() } }.getOrDefault("# No disponible\n\nNo se encontró el documento.")

/** Política de privacidad o términos, leídos de assets (copia de docs/legal): funciona sin red. */
@Composable
fun LegalScreen(asset: String, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val blocks = remember(asset) { parseLegal(readAsset(context, asset)) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.sm),
    ) {
        TextButton(onClick = onBack) { Text("← Volver", color = GymTheme.extended.evidence) }
        blocks.forEach { block ->
            when (block) {
                is LegalBlock.Heading -> Text(
                    block.text,
                    style = if (block.level == 1) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() }.padding(top = if (block.level == 1) 0.dp else GymSpacing.md),
                )
                is LegalBlock.Paragraph -> Text(styled(block.text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                is LegalBlock.Bullet -> Row(horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                    Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(styled(block.text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

