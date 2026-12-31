package com.cubeye.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cubeye.alg.AlgCaseJson
import com.cubeye.cube.FaceletCube
import com.cubeye.ui.CubeEyeViewModel
import com.cubeye.ui.CubeGreen
import com.cubeye.ui.CubeMuted
import com.cubeye.ui.CubeText
import com.cubeye.ui.GlassCard
import com.cubeye.ui.SectionTitle
import com.cubeye.ui.TopBar
import com.cubeye.ui.components.Cube3DView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CaseListScreen(vm: CubeEyeViewModel, setId: String) {
    val set = vm.repo.set(setId)
    var query by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        TopBar(set?.title ?: "Casos", onBack = { vm.openLearn() })
        if (set == null) {
            Text("Conjunto não encontrado.", color = CubeMuted, modifier = Modifier.padding(18.dp))
            return@Column
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Buscar caso…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                )
            }
            val filtered = set.cases.filter {
                query.isBlank() || it.title.contains(query, true) || it.id.contains(query, true)
            }
            val grouped = filtered.groupBy { it.group.ifBlank { "Casos" } }
            grouped.forEach { (group, cases) ->
                item { SectionTitle("$group · ${cases.size}") }
                items(cases.sortedBy { it.title }, key = { it.id }) { c -> CaseRow(vm, setId, c) }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun CaseRow(vm: CubeEyeViewModel, setId: String, c: AlgCaseJson) {
    val learned = "${setId}/${c.id}" in vm.learned
    // Reuse the cached state when returning to a row; compute off the main
    // thread on first sight so scrolling the catalogue stays smooth.
    var state by remember(setId, c.id) { mutableStateOf(vm.cachedCaseState(setId, c)) }
    LaunchedEffect(setId, c.id) {
        if (state == null) {
            state = withContext(Dispatchers.Default) { vm.caseState(setId, c) }
        }
    }
    GlassCard(onClick = { vm.openCase(setId, c.id) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CaseThumbnail(state)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.title, color = CubeText, style = MaterialTheme.typography.titleSmall)
                    if (learned) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = CubeGreen, modifier = Modifier.width(16.dp))
                    }
                }
                c.primaryAlg?.let {
                    Text(
                        it,
                        color = CubeMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = CubeMuted)
        }
    }
}

/**
 * Small isometric preview of the case, so the cube shape is visible before
 * opening the formula. Keeps a fixed footprint while the state is computed
 * off the main thread.
 */
@Composable
private fun CaseThumbnail(state: FaceletCube?) {
    Box(
        Modifier
            .size(60.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0A1020)),
        contentAlignment = Alignment.Center,
    ) {
        if (state != null) {
            Cube3DView(state, Modifier.fillMaxSize())
        }
    }
}
