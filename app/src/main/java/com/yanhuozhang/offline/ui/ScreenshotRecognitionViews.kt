package com.yanhuozhang.offline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yanhuozhang.offline.core.LedgerTime
import com.yanhuozhang.offline.data.LedgerRecordEntity
import com.yanhuozhang.offline.ui.theme.yanHuoColors
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

/** 识别结束后显示在表单顶部的提示，表单关闭前一直保留。 */
internal sealed interface ScreenshotNotice {
    data class Filled(val warnings: List<String>) : ScreenshotNotice

    data class Failed(val reason: String) : ScreenshotNotice
}

@Composable
internal fun ScreenshotRecognitionEntry(
    available: Boolean,
    runningRequestId: Long?,
    onPick: () -> Unit,
    onCancel: () -> Unit,
) {
    if (runningRequestId == null) {
        YanHuoActionPanel(
            onClick = { if (available) onPick() },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            containerColor = if (available) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(34.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = yanHuoColors.iconTileBg,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (available) {
                                yanHuoColors.iconTileFg
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "从支付截图识别",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (available) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (available) "自动填充支付宝、美团、抖音等截图字段" else "需先在设置中启用 DeepSeek 并填写 API Key",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (available) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        return
    }

    var elapsedSeconds by remember(runningRequestId) { mutableIntStateOf(0) }
    LaunchedEffect(runningRequestId) {
        while (true) {
            delay(1_000)
            elapsedSeconds += 1
        }
    }
    YanHuoPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        containerColor = yanHuoColors.incomeSoft,
        showHairline = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(
                modifier = Modifier.weight(1f).padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "正在识别截图…",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "思考模式可能需要几十秒 · 已用 $elapsedSeconds 秒",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            TextButton(onClick = onCancel) {
                Text("取消")
            }
        }
    }
}

@Composable
internal fun ScreenshotNoticePanel(notice: ScreenshotNotice) {
    val (containerColor, contentColor) = when (notice) {
        is ScreenshotNotice.Filled ->
            yanHuoColors.brandContainer to yanHuoColors.brandPrimary
        is ScreenshotNotice.Failed ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            when (notice) {
                is ScreenshotNotice.Filled -> {
                    Text(
                        text = "已根据截图填充，请核对后保存",
                        color = contentColor,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    for (warning in notice.warnings) {
                        Text(
                            text = "· $warning",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                is ScreenshotNotice.Failed -> {
                    Text(
                        text = "截图识别未完成",
                        color = contentColor,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = notice.reason,
                        color = contentColor,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
internal fun PossibleDuplicatePanel(records: List<LedgerRecordEntity>) {
    val formatter = remember { DateTimeFormatter.ofPattern("MM-dd HH:mm") }
    val zone = LedgerTime.zone
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = yanHuoColors.warningSoft,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "可能已经记过这笔",
                color = yanHuoColors.warningAccent,
                style = MaterialTheme.typography.titleSmall,
            )
            for (record in records) {
                val time = formatter.format(Instant.ofEpochMilli(record.transactionTimeMillis).atZone(zone))
                val description = record.counterparty?.takeIf { text -> text.isNotBlank() }
                    ?: record.note.takeIf { text -> text.isNotBlank() }
                    ?: paymentChannelLabel(record.paymentChannel)
                Row {
                    Text(
                        text = "$time · ${formatMoney(record.amountCents)}",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = " · $description",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = "如果是同一笔，取消即可；确认不是再保存。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
