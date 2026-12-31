package com.cubeye.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cubeye.ui.ColorPalette
import com.cubeye.ui.CubeGreen
import com.cubeye.ui.CubeMuted
import com.cubeye.ui.CubePink
import com.cubeye.ui.CubeText
import com.cubeye.ui.CubeEyeViewModel
import com.cubeye.ui.GlassCard
import com.cubeye.ui.PrimaryButton
import com.cubeye.ui.TopBar
import com.cubeye.ui.components.CubeNet

@Composable
fun ReviewScreen(vm: CubeEyeViewModel) {
    val validation = remember(vm.cube) { vm.cube.validate() }
    Column(Modifier.fillMaxSize()) {
        TopBar("Revisar estado", onBack = { vm.backFromReview() })
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Text(
                "Confira as cores. Toque em qualquer adesivo para corrigir.",
                color = CubeMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            CubeNet(
                cube = vm.cube,
                modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f),
                editable = true,
                onCellTap = { face, row, col -> vm.setCell(face, row, col, vm.manualColor) },
            )
            Spacer(Modifier.height(14.dp))
            ColorPalette(vm.manualColor) { vm.manualColor = it }

            if (vm.scanFaces.size in 1..5) {
                Spacer(Modifier.height(14.dp))
                GlassCard(borderColor = CubePink.copy(alpha = 0.4f)) {
                    Text(
                        "Scanner incompleto: ${vm.scanFaces.size}/6 faces. " +
                            "Volte para continuar escaneando ou monte o net manualmente.",
                        color = CubeText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            val scanWarning = vm.scanError
            if (validation.ok && scanWarning != null) {
                // A legal cube can still be a doubtful reading (repeated face, or
                // photos that fit more than one cube): never show it as certain.
                GlassCard(borderColor = Color(0xFFFB7185).copy(alpha = 0.5f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color(0xFFFB7185))
                            Text(
                                "  Estado possível, mas a leitura é duvidosa:",
                                color = Color(0xFFFB7185),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Text("• $scanWarning", color = CubeMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else if (validation.ok) {
                GlassCard(borderColor = CubeGreen.copy(alpha = 0.45f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = CubeGreen)
                        Spacer(Modifier.height(0.dp))
                        Text(
                            "  Estado válido e resolvível.",
                            color = CubeGreen,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            } else {
                GlassCard(borderColor = Color(0xFFFB7185).copy(alpha = 0.5f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color(0xFFFB7185))
                            Text("  Revise estas cores:", color = Color(0xFFFB7185), style = MaterialTheme.typography.bodyMedium)
                        }
                        validation.errors.take(4).forEach {
                            Text("• $it", color = CubeMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        vm.scanError?.takeIf { it !in validation.errors }?.let {
                            Text("• $it", color = CubeMuted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            PrimaryButton("Resolver e analisar", Modifier.fillMaxWidth(), enabled = validation.ok) {
                vm.openAnalysis(vm.cube)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { vm.openScan() },
                    modifier = Modifier.weight(1f).height(50.dp),
                ) { Text("Escanear de novo") }
                OutlinedButton(
                    onClick = { vm.randomCube() },
                    modifier = Modifier.weight(1f).height(50.dp),
                ) { Text("Aleatório") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
