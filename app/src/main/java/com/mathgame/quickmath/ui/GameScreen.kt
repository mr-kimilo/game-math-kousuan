package com.mathgame.quickmath.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mathgame.quickmath.Feedback
import com.mathgame.quickmath.GameUiState
import com.mathgame.quickmath.GameViewModel
import com.mathgame.quickmath.ui.theme.BrandGreen
import com.mathgame.quickmath.ui.theme.BrandGreenLight
import com.mathgame.quickmath.ui.theme.BrandOrange
import com.mathgame.quickmath.ui.theme.BrandOrangeLight
import com.mathgame.quickmath.ui.theme.BrandRed
import com.mathgame.quickmath.ui.theme.BrandRedLight
import kotlin.math.roundToInt

@Composable
fun GameScreen(state: GameUiState, viewModel: GameViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.pause()
                Lifecycle.Event.ON_START -> viewModel.resume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler { viewModel.requestExit() }

    val question = state.currentQuestion ?: return
    val progress = if (state.budgetMs > 0L) {
        (state.remainingMs.toFloat() / state.budgetMs).coerceIn(0f, 1f)
    } else 0f
    val timeColor by animateColorAsState(
        targetValue = when {
            state.feedback != null -> MaterialTheme.colorScheme.primary
            progress > 0.5f -> BrandGreen
            progress > 0.25f -> BrandOrange
            else -> BrandRed
        },
        label = "timeColor"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "第 ${state.index + 1} / ${state.questions.size} 题",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "答对 ${state.correctCount} 题",
                style = MaterialTheme.typography.labelLarge,
                color = BrandGreen
            )
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = viewModel::requestExit) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "结束练习",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp),
            color = timeColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )

        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (state.readingQuestion) Icons.Rounded.VolumeUp else Icons.Rounded.Schedule,
                contentDescription = null,
                tint = timeColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (state.readingQuestion) {
                    "正在朗读题目…"
                } else {
                    "剩余 ${formatSeconds(state.remainingMs)} 秒"
                },
                style = MaterialTheme.typography.labelLarge,
                color = timeColor
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "每题 ${state.config.secondsPerQuestion} 秒",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${question.text} =",
                    fontSize = 50.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(26.dp))
                AnswerBox(state)
                Spacer(Modifier.height(14.dp))
                FeedbackLine(state)
            }
        }

        Keypad(
            enabled = state.feedback == null,
            submitEnabled = state.input.isNotEmpty() && state.feedback == null,
            onDigit = viewModel::pressDigit,
            onDelete = viewModel::pressDelete,
            onSubmit = viewModel::submitAnswer
        )

        Spacer(Modifier.height(16.dp))
    }

    if (state.confirmExit) {
        AlertDialog(
            onDismissRequest = viewModel::dismissExit,
            title = { Text("结束本次练习？") },
            text = { Text("本次练习的成绩不会被记录。") },
            confirmButton = {
                TextButton(onClick = viewModel::exitToSetup) { Text("结束") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissExit) { Text("继续练习") }
            }
        )
    }
}

@Composable
private fun AnswerBox(state: GameUiState) {
    val feedback = state.feedback
    val container by animateColorAsState(
        targetValue = when (feedback) {
            Feedback.CORRECT -> BrandGreenLight
            Feedback.WRONG -> BrandRedLight
            Feedback.TIMEOUT -> BrandOrangeLight
            null -> MaterialTheme.colorScheme.surface
        },
        label = "answerContainer"
    )
    val border by animateColorAsState(
        targetValue = when (feedback) {
            Feedback.CORRECT -> BrandGreen
            Feedback.WRONG -> BrandRed
            Feedback.TIMEOUT -> BrandOrange
            null -> MaterialTheme.colorScheme.primary
        },
        label = "answerBorder"
    )
    val contentColor = when (feedback) {
        Feedback.CORRECT -> BrandGreen
        Feedback.WRONG -> BrandRed
        Feedback.TIMEOUT -> BrandOrange
        null -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = container,
        border = BorderStroke(2.dp, border),
        modifier = Modifier
            .width(240.dp)
            .height(96.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = state.input.ifEmpty { "?" },
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
                color = if (state.input.isEmpty()) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                } else contentColor
            )
        }
    }
}

@Composable
private fun FeedbackLine(state: GameUiState) {
    val question = state.currentQuestion ?: return
    val text = when (state.feedback) {
        Feedback.CORRECT -> "太棒了，答对啦！"
        Feedback.WRONG -> "答错了，正确答案是 ${question.answer}"
        Feedback.TIMEOUT -> "时间到，正确答案是 ${question.answer}"
        null -> "输入答案后点击 ✓ 提交"
    }
    val color = when (state.feedback) {
        Feedback.CORRECT -> BrandGreen
        Feedback.WRONG -> BrandRed
        Feedback.TIMEOUT -> BrandOrange
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = color
    )
}

@Composable
private fun Keypad(
    enabled: Boolean,
    submitEnabled: Boolean,
    onDigit: (Int) -> Unit,
    onDelete: () -> Unit,
    onSubmit: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val rows = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { digit ->
                    KeyButton(
                        modifier = Modifier.weight(1f),
                        enabled = enabled,
                        onClick = {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            onDigit(digit)
                        }
                    ) {
                        Text(
                            text = digit.toString(),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KeyButton(
                modifier = Modifier.weight(1f),
                enabled = enabled,
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    onDelete()
                }
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = "删除",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }
            KeyButton(
                modifier = Modifier.weight(1f),
                enabled = enabled,
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    onDigit(0)
                }
            ) {
                Text(
                    text = "0",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            KeyButton(
                modifier = Modifier.weight(1f),
                enabled = submitEnabled,
                containerColor = if (submitEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    onSubmit()
                }
            ) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = "提交答案",
                    tint = if (submitEnabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun KeyButton(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(62.dp),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        tonalElevation = if (containerColor == MaterialTheme.colorScheme.surface) 0.dp else 0.dp,
        shadowElevation = 0.dp,
        border = if (containerColor == MaterialTheme.colorScheme.surface) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        } else null
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}
