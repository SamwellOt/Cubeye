package com.cubeye.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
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
            else -> vm.goHome()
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
    ) {
        when (val screen = vm.screen) {
            Screen.Home -> HomeScreen(vm)
            Screen.Scan -> ScanScreen(vm)
            Screen.Review -> ReviewScreen(vm)
            Screen.Analysis -> AnalysisScreen(vm)
            Screen.Learn -> LearnScreen(vm)
            is Screen.CaseList -> CaseListScreen(vm, screen.setId)
            is Screen.CaseDetail -> CaseDetailScreen(vm, screen.setId, screen.caseId)
            Screen.Settings -> SettingsScreen(vm)
            Screen.LastLayer -> LastLayerScreen(vm)
            Screen.MultiScan -> MultiScanScreen(vm)
        }
    }
}
