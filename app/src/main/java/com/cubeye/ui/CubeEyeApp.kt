package com.cubeye.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cubeye.ui.screens.AnalysisScreen
import com.cubeye.ui.screens.CaseDetailScreen
import com.cubeye.ui.screens.CaseListScreen
import com.cubeye.ui.screens.HomeScreen
import com.cubeye.ui.screens.LastLayerScreen
import com.cubeye.ui.screens.LearnScreen
import com.cubeye.ui.screens.MultiScanScreen
import com.cubeye.ui.screens.ReviewScreen
import com.cubeye.ui.screens.ScanScreen
import com.cubeye.ui.screens.SettingsScreen

@Composable
fun CubeEyeApp(vm: CubeEyeViewModel = viewModel()) {
    BackHandler(enabled = vm.screen !is Screen.Home) {
        when (val s = vm.screen) {
            is Screen.CaseDetail -> vm.backFromCase(s.setId)
            is Screen.CaseList -> vm.openLearn()
            Screen.Review -> vm.backFromReview()
            else -> vm.goHome()
        }
    }

    // Search text and scroll position of a case list survive opening one of its
    // cases, and are dropped once the user leaves for any other screen.
    val caseLists = rememberSaveableStateHolder()
    var openList by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(vm.screen) {
        when (val s = vm.screen) {
            is Screen.CaseList -> openList = s.setId
            is Screen.CaseDetail -> Unit
            else -> {
                openList?.let { caseLists.removeState(it) }
                openList = null
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(CubeBackground, androidx.compose.ui.graphics.Color(0xFF070B16), CubeBackground)
                )
            )
            .systemBarsPadding()
            .imePadding()
    ) {
        when (val screen = vm.screen) {
            Screen.Home -> HomeScreen(vm)
            Screen.Scan -> ScanScreen(vm)
            Screen.Review -> ReviewScreen(vm)
            Screen.Analysis -> AnalysisScreen(vm)
            Screen.Learn -> LearnScreen(vm)
            is Screen.CaseList -> caseLists.SaveableStateProvider(screen.setId) {
                CaseListScreen(vm, screen.setId)
            }
            is Screen.CaseDetail -> CaseDetailScreen(vm, screen.setId, screen.caseId)
            Screen.Settings -> SettingsScreen(vm)
            Screen.LastLayer -> LastLayerScreen(vm)
            Screen.MultiScan -> MultiScanScreen(vm)
        }
    }
}
