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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.cubeye.alg.AlgSet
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

@Composable
fun LearnScreen(vm: CubeEyeViewModel) {
    var query by remember { mutableStateOf("") }
    val sets = remember(vm.repo) {
        vm.repo.all().filter { it.json.puzzle == "cube3" }
    }
    val filtered = remember(query, sets) {
        if (query.isBlank()) sets else sets.filter {
            it.title.contains(query, true) || it.cases.any { c -> c.title.contains(query, true) }
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Aprender", onBack = { vm.goHome() }, actions = {
            IconButton(onClick = { vm.openSettings() }) {
                Icon(Icons.Rounded.Settings, contentDescription = null, tint = CubeMuted)
            }
        })
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                GlassCard(borderColor = CubeGreen.copy(alpha = 0.3f)) {
                    Column {
                        Pill("BIBLIOTECA OFFLINE", CubeGreen)
                        Spacer(Modifier.height(8.dp))
                        Text("Algoritmos de verdade, verificados no motor.", style = MaterialTheme.typography.titleLarge, color = CubeText)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${sets.sumOf { it.cases.size }} casos · 3×3 · CFOP, Roux, ZBLL, COLL, ELL. " +
                                "Cada algoritmo foi aplicado no simulador antes de entrar na lista.",
                            color = CubeMuted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Buscar caso ou conjunto…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                )
            }
            val groups = filtered.groupBy { it.json.method.ifBlank { "Outros" }.uppercase() }
            groups.forEach { (method, list) ->
                item { SectionTitle(method) }
                items(list.sortedBy { it.title }) { set -> SetCard(vm, set) }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SetCard(vm: CubeEyeViewModel, set: AlgSet) {
    val learned = vm.learned.count { it.startsWith("${set.id}/") }
    GlassCard(onClick = { vm.openSet(set.id) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(set.title, style = MaterialTheme.typography.titleMedium, color = CubeText)
                    Spacer(Modifier.width(8.dp))
                    Pill("${set.cases.size}", when (set.json.method.lowercase()) {
                        "cfop" -> CubeGreen
                        "roux" -> CubeBlue
                        else -> CubePink
                    })
                }
                Text(
                    set.cases.take(3).joinToString(" · ") { it.title },
                    color = CubeMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                )
                if (learned > 0) {
                    Text("$learned aprendidos", color = CubeGreen, style = MaterialTheme.typography.labelSmall)
                }
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = CubeMuted)
        }
    }
}
