package com.cubeye.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cubeye.cube.FaceletCube
import com.cubeye.method.Method
import com.cubeye.ui.CubeAmber
import com.cubeye.ui.CubeBlue
import com.cubeye.ui.CubeGreen
import com.cubeye.ui.CubeMuted
import com.cubeye.ui.CubePink
import com.cubeye.ui.CubeText
import com.cubeye.ui.CubeEyeViewModel
import com.cubeye.ui.GlassCard
import com.cubeye.ui.Pill
import com.cubeye.ui.PrimaryButton
import com.cubeye.ui.Screen
import com.cubeye.ui.SectionTitle
import com.cubeye.ui.components.Cube3DView

@Composable
fun HomeScreen(vm: CubeEyeViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("CubeEye", style = MaterialTheme.typography.displaySmall, color = CubeText)
                Text("veja · entenda · resolva", color = CubeMuted, style = MaterialTheme.typography.bodyMedium)
            }
            IconButton(onClick = { vm.openSettings() }) {
                Icon(Icons.Rounded.Settings, contentDescription = "Configurações", tint = CubeMuted)
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard(borderColor = CubeGreen.copy(alpha = 0.35f)) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Pill("CÂMERA + SOLVER", CubeGreen)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Aponte. Escaneie.\nResolva.",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CubeText,
                            lineHeight = 32.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Leia o cubo pela câmera, receba a fórmula da próxima etapa e entenda a complexidade do estado.",
                            color = CubeMuted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Cube3DView(FaceletCube.solved(), Modifier.size(128.dp))
                }
                Spacer(Modifier.height(14.dp))
                PrimaryButton("Escanear cubo", Modifier.fillMaxWidth()) { vm.openScan() }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            QuickAction("Aleatório", Icons.Rounded.Shuffle, CubeBlue, Modifier.weight(1f)) { vm.randomCube() }
            QuickAction("Manual", Icons.Rounded.Edit, CubePink, Modifier.weight(1f)) {
                vm.cube = FaceletCube.solved()
                vm.screen = Screen.Review
            }
            QuickAction("Aprender", Icons.Rounded.MenuBook, CubeGreen, Modifier.weight(1f)) { vm.openLearn() }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            QuickAction("Última camada", Icons.Rounded.Layers, CubeAmber, Modifier.weight(1f)) {
                vm.openLastLayer()
            }
            QuickAction("Vídeo 360°", Icons.Rounded.Videocam, CubeBlue, Modifier.weight(1f)) {
                vm.openMultiScan()
            }
        }

        SectionTitle("O que o CubeEye faz")
        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FeatureRow(Icons.Rounded.CameraAlt, "Scanner de 6 faces", "Clustering em CIELAB com 9 adesivos por cor — funciona com qualquer esquema de cores.")
                FeatureRow(Icons.Rounded.Layers, "Última camada em 3 faces", "Confirme o F2L e leia U + F + R: OLL e PLL por 2-sided recognition.")
                FeatureRow(Icons.Rounded.Videocam, "Vídeo 360°", "Gire o cubo e o app acumula as faces; U e D guiados fecham as 6.")
                FeatureRow(Icons.Rounded.AutoAwesome, "Coach por método", "CFOP, Roux, ZZ, LBL e Kociemba. OLL, PLL, CMLL, LSE e ZBLL reconhecidos.")
                FeatureRow(Icons.Rounded.Speed, "Métricas reais", "Movimentos, dificuldade, raridade do estado, TPS e tempo potencial.")
            }
        }

        SectionTitle("Métodos")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Method.entries) { m ->
                Pill(m.displayName, when (m) {
                    Method.CFOP -> CubeGreen
                    Method.ROUX -> CubeBlue
                    Method.ZZ -> CubePink
                    else -> CubeMuted
                })
            }
        }

        SectionTitle("Como funciona")
        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Step("1", "Escaneie", "Mostre as 6 faces para a câmera (ou corrija o net na mão).")
                Step("2", "Entenda", "O app identifica a etapa do método escolhido e mostra a fórmula.")
                Step("3", "Evolua", "Compare métodos, veja a complexidade e treine os algoritmos.")
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            "Tudo roda no dispositivo. Nenhuma imagem sai do celular.",
            color = CubeMuted,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun QuickAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    GlassCard(modifier = modifier, onClick = onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Icon(icon, contentDescription = null, tint = color)
            Spacer(Modifier.height(6.dp))
            Text(label, color = CubeText, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun FeatureRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = CubeGreen, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = CubeText, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
            Text(body, color = CubeMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Step(number: String, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            number,
            color = CubeGreen,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.width(26.dp),
        )
        Column {
            Text(title, color = CubeText, fontWeight = FontWeight.SemiBold)
            Text(body, color = CubeMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}
