package com.mathgame.quickmath

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mathgame.quickmath.ui.GameScreen
import com.mathgame.quickmath.ui.HomeScreen
import com.mathgame.quickmath.ui.RecordsDialog
import com.mathgame.quickmath.ui.ResultScreen
import com.mathgame.quickmath.ui.theme.QuickMathTheme

@Composable
fun QuickMathApp(viewModel: GameViewModel) {
    QuickMathTheme {
        val state = viewModel.uiState

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                when (state.phase) {
                    Phase.SETUP -> HomeScreen(state, viewModel)
                    Phase.PLAYING -> GameScreen(state, viewModel)
                    Phase.FINISHED -> ResultScreen(state, viewModel)
                }
            }
        }

        if (state.phase == Phase.FINISHED) {
            BackHandler { viewModel.backToSetup() }
        }

        if (state.showRecords) {
            RecordsDialog(
                records = state.records,
                onDismiss = { viewModel.openRecords(false) },
                onClear = viewModel::clearRecords
            )
        }
    }
}
