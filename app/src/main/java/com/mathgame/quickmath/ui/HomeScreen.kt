package com.mathgame.quickmath.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mathgame.quickmath.GameUiState
import com.mathgame.quickmath.GameViewModel
import com.mathgame.quickmath.model.Operation
import com.mathgame.quickmath.ui.theme.BrandGreen
import com.mathgame.quickmath.ui.theme.BrandOrange

private val rangeOptions = listOf("10以内" to 10, "20以内" to 20, "50以内" to 50, "100以内" to 100)
private val countOptions = listOf("10题" to 10, "20题" to 20, "30题" to 30, "50题" to 50)
private val secondsOptions = listOf("5秒" to 5, "10秒" to 10, "15秒" to 15, "20秒" to 20, "30秒" to 30)

@Composable
fun HomeScreen(state: GameUiState, viewModel: GameViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Header()
        Spacer(Modifier.height(20.dp))

        SectionCard(title = "运算类型", subtitle = "可多选") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Operation.entries.forEach { operation ->
                    OperationChip(
                        operation = operation,
                        selected = operation in state.config.operations,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.toggleOperation(operation) }
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        SectionCard(title = "计算范围", subtitle = "加减法结果不超过该范围") {
            OptionRow(
                options = rangeOptions,
                selected = state.config.range,
                onSelect = viewModel::setRange
            )
        }

        Spacer(Modifier.height(14.dp))

        SectionCard(title = "出题数量") {
            OptionRow(
                options = countOptions,
                selected = state.config.questionCount,
                onSelect = viewModel::setQuestionCount
            )
        }

        Spacer(Modifier.height(14.dp))

        SectionCard(title = "每题限时", subtitle = "超时自动进入下一题") {
            OptionRow(
                options = secondsOptions,
                selected = state.config.secondsPerQuestion,
                onSelect = viewModel::setSeconds,
                modifier = Modifier.fillMaxWidth()
            )
        }

        SectionCard(title = "语音朗读", subtitle = "读题 · 读秒 · 判定") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (state.voiceEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    contentDescription = null,
                    tint = if (state.voiceEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (state.voiceEnabled) "已开启朗读" else "已关闭朗读",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "朗读题目、最后 3 秒读秒、判定对错",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = state.voiceEnabled, onCheckedChange = { viewModel.toggleVoice() })
            }
            Spacer(Modifier.height(10.dp))
            TextButton(
                onClick = viewModel::previewVoice,
                enabled = state.voiceEnabled,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(
                    Icons.Rounded.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("试听语音")
            }
        }

        Spacer(Modifier.height(22.dp))

        Button(
            onClick = viewModel::startGame,
            enabled = state.config.operations.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            contentPadding = PaddingValues(horizontal = 20.dp)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            Text("开始练习", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }

        if (state.config.operations.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "请至少选择一种运算类型",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(Modifier.height(26.dp))

        RecentRecordsHeader(
            onShowAll = { viewModel.showRecords(true) },
            hasRecords = state.records.isNotEmpty()
        )
        Spacer(Modifier.height(10.dp))
        if (state.records.isEmpty()) {
            EmptyRecordsHint()
        } else {
            state.records.take(3).forEach { record ->
                RecordRow(
                    title = record.configLabel,
                    subtitle = formatRecordTime(record.timestamp),
                    score = "${record.correct}/${record.total}",
                    detail = "平均 ${formatSeconds(record.avgMs)} 秒"
                )
                Spacer(Modifier.height(8.dp))
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(58.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("±", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "口算小达人",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = "随机出题",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "每天几分钟，口算又快又准",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OperationChip(
    operation: Operation,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    if (selected) {
        Surface(
            onClick = onClick,
            modifier = modifier.height(56.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primary
        ) {
            OperationChipContent(operation, Color.White)
        }
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier.height(56.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            OperationChipContent(operation, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OperationChipContent(operation: Operation, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(
            text = operation.symbol,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = operation.label,
            style = MaterialTheme.typography.labelMedium,
            color = color
        )
    }
}

@Composable
private fun RecentRecordsHeader(onShowAll: () -> Unit, hasRecords: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Rounded.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "最近成绩",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.weight(1f))
        if (hasRecords) {
            TextButton(onClick = onShowAll) {
                Text("全部记录")
            }
        }
    }
}

@Composable
private fun EmptyRecordsHint() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = BrandOrange,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "还没有成绩，完成一次练习就能看到记录啦",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RecordRow(
    title: String,
    subtitle: String,
    score: String,
    detail: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = score,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandGreen
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

