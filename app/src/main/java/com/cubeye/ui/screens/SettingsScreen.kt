package com.cubeye.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cubeye.method.Method
import com.cubeye.ui.CubeBlue
import com.cubeye.ui.CubeEyeViewModel
import com.cubeye.ui.CubeGreen
import com.cubeye.ui.CubeMuted
import com.cubeye.ui.CubePink
import com.cubeye.ui.CubeText
import com.cubeye.ui.GlassCard
import com.cubeye.ui.Pill
import com.cubeye.ui.SectionTitle
import com.cubeye.ui.TopBar
import java.util.Locale

@Composable
fun SettingsScreen(vm: CubeEyeViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar("Configurações", onBack = { vm.goHome() })
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            SectionTitle("Seu nível de velocidade")
            GlassCard {
                Column {
                    Text(
                        "${String.format(Locale("pt","BR"), "%.1f", vm.tps)} TPS",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CubeGreen,
                    )
                    Text(
                        "Usado para estimar tempos na análise. 2 TPS = casual; 4–5 TPS = avançado; 8+ = elite.",
                        color = CubeMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Slider(
                        value = vm.tps,
                        onValueChange = { vm.updateTps(it) },
                        valueRange = 1f..12f,
                    )
                }
            }

            SectionTitle("Método padrão")
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Method.entries.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { m ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (m == vm.selectedMethod) CubeGreen.copy(alpha = 0.16f) else Color(0xFF0A1020),
                                    border = BorderStroke(1.dp, if (m == vm.selectedMethod) CubeGreen else com.cubeye.ui.CubeOutline),
                                    modifier = Modifier.weight(1f).clickable {
                                        vm.setDefaultMethod(m)
                                    },
                                ) {
                                    Column(Modifier.padding(10.dp)) {
                                        Text(m.displayName, color = if (m == vm.selectedMethod) CubeGreen else CubeText, style = MaterialTheme.typography.labelLarge)
                                        Text(m.subtitle, color = CubeMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SectionTitle("Scanner")
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("6 FACES", CubeBlue)
                    Text(
                        "O modo atual guia você por 6 capturas. O app agrupa os 54 adesivos em CIELAB e força " +
                            "exatamente 9 por cor — por isso funciona com luz variada e esquemas de cor diferentes.",
                        color = CubeMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Modo de 3 faces para a última camada e rastreamento em vídeo estão no roteiro. " +
                            "A limitação é matemática: 3 ou 4 faces não determinam o cubo em geral (Eigler, 2026).",
                        color = CubeMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            SectionTitle("Privacidade")
            GlassCard {
                Text(
                    "Tudo roda no dispositivo. As imagens da câmera são processadas em memória e nunca são enviadas. " +
                        "Não há conta, anúncio ou rastreamento.",
                    color = CubeMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            SectionTitle("Créditos e licenças")
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Credit("min2phase", "Solver two-phase de Shuang Chen — licença dupla GPLv3/MIT, usada sob MIT.")
                    Credit("Base de algoritmos", "SpeedCubeDB / CubeSkills via datasets comunitários MIT (cellonty/cube-trainer, @moishy/algsets).")
                    Credit("ZBLL", "472 casos de ZBLL — Roman Strakhov / SpeedCubeDB / @moishy/algsets.")
                    Credit("Teoria", "Eigler (2026) sobre reconstrução de 3–5 faces; cube20.org para a distribuição de distâncias.")
                    Credit("App", "CubeEye · Kotlin + Jetpack Compose · CameraX · offline.")
                }
            }

            SectionTitle("Progresso")
            GlassCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${vm.learned.size} algoritmos marcados",
                        color = CubeText,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CubePink.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CubePink.copy(alpha = 0.4f)),
                        modifier = Modifier.clickable { vm.resetLearned() },
                    ) {
                        Text("Zerar", color = CubePink, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
            }
            Spacer(Modifier.height(26.dp))
        }
    }
}

@Composable
private fun Credit(title: String, body: String) {
    Column {
        Text(title, color = CubeText, style = MaterialTheme.typography.labelLarge)
        Text(body, color = CubeMuted, style = MaterialTheme.typography.bodySmall)
    }
}
