package com.cubeye.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Voltar", tint = CubeText)
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = CubeText,
            modifier = Modifier.weight(1f),
        )
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

typealias RowScope = androidx.compose.foundation.layout.RowScope

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    borderColor: Color = CubeOutline,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val base = Modifier
        .fillMaxWidth()
        .clip(shape)
        .background(
            Brush.linearGradient(
                listOf(CubeSurface, CubeSurfaceVariant.copy(alpha = 0.75f))
            )
        )
        .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    Surface(
        modifier = modifier.then(base),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun Pill(text: String, color: Color = CubeBlue, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
    ) {
        Text(
            text,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
fun SectionTitle(text: String, trailing: @Composable (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = CubeText, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(54.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = CubeGreen, contentColor = Color(0xFF052E16)),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun MetricCard(title: String, value: String, subtitle: String? = null, accent: Color = CubeBlue, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier) {
        Column {
            Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = CubeMuted, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, color = accent, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CubeMuted)
            }
        }
    }
}

@Composable
fun FormulaCard(formula: String, onCopy: (() -> Unit)? = null, accent: Color = CubeGreen) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF070B16),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                formula,
                fontFamily = FontFamily.Monospace,
                fontSize = 17.sp,
                color = accent,
                lineHeight = 24.sp,
                modifier = Modifier.weight(1f),
            )
            if (onCopy != null) {
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copiar", tint = CubeMuted)
                }
            }
        }
    }
}

@Composable
fun StageProgress(progress: Float, label: String) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = CubeMuted)
            Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = CubeGreen)
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp)),
            color = CubeGreen,
            trackColor = CubeSurfaceVariant,
        )
    }
}

@Composable
fun ColorPalette(selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        FaceColors.forEachIndexed { i, color ->
            Box(
                Modifier
                    .size(if (i == selected) 38.dp else 30.dp)
                    .clip(CircleShape)
                    .background(color)
                    .then(
                        if (i == selected) Modifier
                            .padding(2.dp)
                            .clip(CircleShape)
                        else Modifier
                    )
                    .clickable { onSelect(i) }
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(FaceColorNames.getOrElse(selected) { "" }, style = MaterialTheme.typography.bodySmall, color = CubeMuted)
    }
}

@Composable
fun MoveChip(text: String, active: Boolean = false, onClick: (() -> Unit)? = null) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) CubeGreen else Color(0xFF0A1020),
        border = BorderStroke(1.dp, if (active) CubeGreen else CubeOutline),
        modifier = Modifier.then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
    ) {
        Text(
            text,
            color = if (active) Color(0xFF052E16) else CubeText,
            fontFamily = FontFamily.Monospace,
            fontSize = 15.sp,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
        )
    }
}

@Composable
fun LoadingBlock(text: String = "Analisando o cubo…") {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = CubeGreen,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(12.dp))
            Text(text, color = CubeMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun KvRow(label: String, value: String, valueColor: Color = CubeText) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = CubeMuted, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = valueColor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
