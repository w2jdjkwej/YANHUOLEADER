package com.yanhuozhang.offline.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yanhuozhang.offline.analysis.AiInsight
import com.yanhuozhang.offline.analysis.MonthlyAiAnalysis
import com.yanhuozhang.offline.analysis.MonthlyAnalysisPayload
import com.yanhuozhang.offline.data.MonthlyAnalysisReportEntity
import com.yanhuozhang.offline.ui.theme.moneyColors
import com.yanhuozhang.offline.ui.theme.yanHuoColors
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.max

@Composable
fun MonthlyAnalysisScreen(
    viewModel: MonthlyAnalysisViewModel,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
) {
    val state by viewModel.detailState.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onBack,
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.5.dp, yanHuoColors.hairline),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column {
                    Text("月度分析", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${state.selectedMonth.year} 年 ${state.selectedMonth.monthValue} 月消费洞察",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = YanHuoDimens.ScreenPadding,
                end = YanHuoDimens.ScreenPadding,
                top = 4.dp,
                bottom = 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "month-selector") {
                MonthPillSelector(
                    months = state.availableMonths,
                    selectedMonth = state.selectedMonth,
                    onSelected = viewModel::selectMonth,
                )
            }
            val local = state.localAnalysis
            if (local == null) {
                item(key = "empty") {
                    MessagePanel(
                        title = "这个月还没有消费或退款记录",
                        description = "有可分析账单后，本地统计和 AI 月报会展示在这里。",
                    )
                }
            } else {
                item(key = "summary") { SummaryOverviewPanel(local) }
                item(key = "ai") {
                    AiReportPanel(
                        ai = state.aiAnalysis,
                        legacyReport = state.report,
                        reportIsCurrent = state.reportIsCurrent,
                        deepSeekEnabled = state.deepSeekEnabled,
                        running = state.running,
                        onGenerate = viewModel::analyzeSelectedMonth,
                    )
                }
                if (state.aiAnalysis?.keyFindings?.isNotEmpty() == true) {
                    item(key = "findings-header") { SectionHeader("关键发现") }
                    items(
                        count = state.aiAnalysis!!.keyFindings.size,
                        key = { index -> "finding-$index" },
                    ) { index ->
                        val finding = state.aiAnalysis!!.keyFindings[index]
                        InsightPanel(
                            title = finding.title,
                            description = finding.description,
                            evidence = finding.evidence,
                            emphasized = finding.importance == "high",
                        )
                    }
                }
                item(key = "category-header") { SectionHeader("分类消费结构") }
                item(key = "categories") { CategoryStatisticsPanel(local, state.aiAnalysis) }
                item(key = "merchant-header") { SectionHeader("商家消费排行") }
                item(key = "merchants") { MerchantStatisticsPanel(local) }
                item(key = "behavior-header") { SectionHeader("消费行为特征") }
                item(key = "behavior") { BehaviorPanel(local, state.aiAnalysis) }
                item(key = "abnormal-header") { SectionHeader("异常与周期候选") }
                item(key = "abnormal") { AbnormalPanel(local, state.aiAnalysis) }
                item(key = "trend-header") { SectionHeader("历史对比") }
                item(key = "trend") { TrendPanel(local, state.aiAnalysis) }
                item(key = "savings-header") { SectionHeader("可优化空间") }
                item(key = "savings") { SavingsPanel(state.aiAnalysis) }
                item(key = "suggestions-header") { SectionHeader("下月建议") }
                item(key = "suggestions") { SuggestionsPanel(state.aiAnalysis) }
            }
        }
    }
}

@Composable
private fun MonthPillSelector(
    months: List<YearMonth>,
    selectedMonth: YearMonth,
    onSelected: (YearMonth) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (month in months) {
            val selected = month == selectedMonth
            Surface(
                onClick = { onSelected(month) },
                shape = CircleShape,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                border = if (selected) null else BorderStroke(0.5.dp, yanHuoColors.hairline),
            ) {
                Text(
                    text = "${month.year}年${month.monthValue}月",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun SummaryOverviewPanel(local: MonthlyAnalysisPayload) {
    val summary = local.summary
    val momChange = summary.monthOverMonthChangeCents
    val momPercent = summary.monthOverMonthChangePercent
    val momText = when {
        summary.previousMonthNetExpenseCents == null -> "暂无上月"
        momPercent == null -> "上月为 0"
        else -> {
            val prefix = if ((momChange ?: 0L) >= 0L) "+" else "-"
            "$prefix${abs(momPercent)}%"
        }
    }
    val momSubtitle = when {
        summary.previousMonthNetExpenseCents == null -> "首月统计"
        momChange == null -> null
        momChange >= 0 -> "多花 ${formatMoney(momChange)}"
        else -> "少花 ${formatMoney(abs(momChange))}"
    }
    val momColor = when {
        momChange == null -> MaterialTheme.colorScheme.onSurface
        momChange > 0 -> moneyColors.expenseAccent
        momChange < 0 -> moneyColors.income
        else -> MaterialTheme.colorScheme.onSurface
    }

    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "本月净支出",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
                AmountText(
                    cents = summary.netExpenseCents,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    symbolScale = 0.58f,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricTile(
                    label = "消费总额",
                    value = formatMoney(summary.grossExpenseCents),
                    subtitle = "${summary.expenseOrderCount} 笔 · 退款 ${formatMoney(summary.refundCents)}",
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "日均净支出",
                    value = summary.averagePerCalendarDayCents?.let(::formatMoney) ?: "暂无",
                    subtitle = "消费 ${summary.spendingDayCount} 天",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricTile(
                    label = "平均单笔",
                    value = summary.averageExpenseCents?.let(::formatMoney) ?: "暂无",
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "相比上月",
                    value = momText,
                    subtitle = momSubtitle,
                    valueColor = momColor,
                    modifier = Modifier.weight(1f),
                )
            }
            summary.largestExpense?.let { largest ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "最大单笔：${formatMoney(largest.amountCents)} · " +
                                "${largest.merchant ?: "未知商家"}（${largest.category}）",
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiReportPanel(
    ai: MonthlyAiAnalysis?,
    legacyReport: MonthlyAnalysisReportEntity?,
    reportIsCurrent: Boolean,
    deepSeekEnabled: Boolean,
    running: Boolean,
    onGenerate: () -> Unit,
) {
    val extended = yanHuoColors
    GradientHeroPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = extended.onObsidian,
                )
                Text(
                    text = "AI 重点结论",
                    color = extended.onObsidianMuted,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            when {
                ai != null -> {
                    Text(
                        text = ai.headline,
                        color = extended.onObsidian,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (ai.overallAssessment.isNotBlank()) {
                        Text(
                            text = ai.overallAssessment,
                            color = extended.onObsidianMuted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                legacyReport != null -> {
                    Text(
                        text = legacyReport.summary,
                        color = extended.onObsidian,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "这是旧版聚合月报，重新生成可查看完整结构化分析。",
                        color = extended.onObsidianMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    listOfNotNull(
                        legacyReport.observation1,
                        legacyReport.observation2,
                        legacyReport.observation3,
                    ).forEach { observation ->
                        Text(
                            text = "· $observation",
                            color = extended.onObsidian,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                else -> {
                    Text(
                        text = "尚未生成 AI 月报",
                        color = extended.onObsidian,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "下方本地统计已可直接查看。点击生成会把当月消费与退款明细发给 DeepSeek 做结构化分析。",
                        color = extended.onObsidianMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (legacyReport != null && !reportIsCurrent) {
                Surface(
                    color = extended.onObsidianGlass,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = "本月账单有新变动，建议重新生成以同步最新结果。",
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        color = extended.onObsidian,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Button(
                onClick = onGenerate,
                enabled = deepSeekEnabled && !running,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = extended.obsidianStart,
                    disabledContainerColor = extended.onObsidianGlass,
                    disabledContentColor = extended.onObsidianMuted,
                ),
            ) {
                Text(
                    text = if (running) "正在分析…" else if (legacyReport == null) "生成本月分析" else "重新生成分析",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            if (!deepSeekEnabled) {
                Text(
                    text = "请先在设置中启用 DeepSeek 并填写 API Key。",
                    color = extended.onObsidianMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun CategoryStatisticsPanel(
    local: MonthlyAnalysisPayload,
    ai: MonthlyAiAnalysis?,
) {
    val maxCategoryExpense = max(1L, local.categoryStatistics.maxOfOrNull { it.netExpenseCents } ?: 1L)
    GroupedCard {
        local.categoryStatistics.forEachIndexed { index, category ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(category.category, style = MaterialTheme.typography.titleMedium)
                    AmountText(
                        cents = category.netExpenseCents,
                        style = MaterialTheme.typography.titleMedium,
                        symbolScale = 0.76f,
                    )
                }
                CategoryProgressBar(
                    fraction = (category.netExpenseCents.toFloat() / maxCategoryExpense.toFloat()),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${category.expenseOrderCount} 笔 · 均值 ${category.averageExpenseCents?.let(::formatMoney) ?: "暂无"}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "占毛支出 ${category.shareOfGrossPercent}%",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                ai?.categoryInsights
                    ?.firstOrNull { insight -> insight.category == category.category }
                    ?.let { insight ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Text(
                                text = insight.insight,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
            }
            if (index != local.categoryStatistics.lastIndex) {
                HairlineDivider()
            }
        }
    }
}

@Composable
private fun MerchantStatisticsPanel(local: MonthlyAnalysisPayload) {
    val topByAmount = local.merchantStatistics.topByAmount
    val topByFrequency = local.merchantStatistics.topByFrequency
    val maxAmount = max(1L, topByAmount.maxOfOrNull { it.totalExpenseCents } ?: 1L)
    val maxFreq = max(1, topByFrequency.maxOfOrNull { it.expenseOrderCount } ?: 1)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("消费金额 TOP 10", style = MaterialTheme.typography.titleMedium)
                if (topByAmount.isEmpty()) {
                    Text("暂无商家数据", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                } else {
                    for ((index, merchant) in topByAmount.withIndex()) {
                        RankedBarRow(
                            rank = index + 1,
                            name = merchant.merchant,
                            trailingText = formatMoney(merchant.totalExpenseCents),
                            fraction = merchant.totalExpenseCents.toFloat() / maxAmount.toFloat(),
                            barColor = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
        YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("消费频次 TOP 10", style = MaterialTheme.typography.titleMedium)
                if (topByFrequency.isEmpty()) {
                    Text("暂无商家数据", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                } else {
                    for ((index, merchant) in topByFrequency.withIndex()) {
                        RankedBarRow(
                            rank = index + 1,
                            name = merchant.merchant,
                            trailingText = "${merchant.expenseOrderCount} 笔 · ${formatMoney(merchant.totalExpenseCents)}",
                            fraction = merchant.expenseOrderCount.toFloat() / maxFreq.toFloat(),
                            barColor = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RankedBarRow(
    rank: Int,
    name: String,
    trailingText: String,
    fraction: Float,
    barColor: Color,
) {
    val isTopThree = rank <= 3
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(24.dp),
            shape = RoundedCornerShape(8.dp),
            color = if (isTopThree) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = rank.toString(),
                    color = if (isTopThree) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = name,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            CategoryProgressBar(
                fraction = fraction,
                color = if (isTopThree) barColor else barColor.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
                height = 5.dp,
            )
        }
    }
}

@Composable
private fun BehaviorPanel(local: MonthlyAnalysisPayload, ai: MonthlyAiAnalysis?) {
    val behavior = local.behaviorStatistics
    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "单笔中位数",
                    value = behavior.medianExpenseCents?.let(::formatMoney) ?: "暂无",
                    subtitle = "P75 / P90: " + listOfNotNull(
                        behavior.p75ExpenseCents?.let(::formatMoney),
                        behavior.p90ExpenseCents?.let(::formatMoney),
                    ).joinToString(" / ").ifBlank { "暂无" },
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "剔除大额后",
                    value = formatMoney(behavior.expenseExcludingLargeCandidatesCents),
                    subtitle = "日常基本盘",
                    modifier = Modifier.weight(1f),
                )
            }
            HairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
            InfoRow(
                "工作日支出",
                "${formatMoney(behavior.workdayWeekend.workday.totalExpenseCents)} · ${behavior.workdayWeekend.workday.expenseOrderCount} 笔",
            )
            InfoRow(
                "周末支出",
                "${formatMoney(behavior.workdayWeekend.weekend.totalExpenseCents)} · ${behavior.workdayWeekend.weekend.expenseOrderCount} 笔",
            )
            if (behavior.timeStatistics.available) {
                behavior.timeStatistics.nightExpense?.let { night ->
                    InfoRow("22:00 后消费", "${formatMoney(night.totalExpenseCents)} · ${night.expenseOrderCount} 笔")
                }
            } else {
                Text(
                    "账单缺少可靠小时精度，已跳过时段分析。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (behavior.highFrequencySmallExpenses.isNotEmpty()) {
                HairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                Text("高频小额候选", style = MaterialTheme.typography.titleSmall)
                for (item in behavior.highFrequencySmallExpenses) {
                    InfoRow(
                        "${item.merchant} · ${item.category}",
                        "${item.expenseOrderCount} 笔 · ${formatMoney(item.totalExpenseCents)}",
                    )
                }
            }
            for (insight in ai?.behaviorInsights.orEmpty()) {
                CompactInsight(insight)
            }
            ai?.dailyExpenseAssessment?.let { assessment ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("日常支出判断", style = MaterialTheme.typography.labelLarge)
                        Text(assessment, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun AbnormalPanel(local: MonthlyAnalysisPayload, ai: MonthlyAiAnalysis?) {
    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "疑似重复",
                    value = "${local.possibleDuplicates.size} 组",
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "疑似周期消费",
                    value = "${local.possibleRecurringPayments.size} 项",
                    modifier = Modifier.weight(1f),
                )
            }
            Text("本地异常增长候选", style = MaterialTheme.typography.titleSmall)
            if (local.historicalStatistics.anomalies.isEmpty()) {
                Text(
                    "历史数据不足或未发现明显增长",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                for (item in local.historicalStatistics.anomalies.take(10)) {
                    InfoRow(
                        "${if (item.type == "category") "分类" else "商家"} · ${item.name}",
                        "+${formatMoney(item.increaseCents)}",
                        valueColor = moneyColors.expenseAccent,
                    )
                }
            }
            for (item in ai?.abnormalExpenses.orEmpty()) CompactInsight(item)
            for (item in ai?.recurringPayments.orEmpty()) CompactInsight(item)
        }
    }
}

@Composable
private fun TrendPanel(local: MonthlyAnalysisPayload, ai: MonthlyAiAnalysis?) {
    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfoRow("可用历史月份", "${local.historicalStatistics.availableMonthCount} 个月")
            local.historicalStatistics.baseline?.let { baseline ->
                InfoRow("正常月度水平", formatMoney(baseline.normalMonthlyExpenseCents))
                InfoRow(
                    "本月偏离",
                    formatMoney(baseline.currentDifferenceCents),
                    valueColor = if (baseline.currentDifferenceCents > 0) moneyColors.expenseAccent else moneyColors.income,
                )
            }
            local.historicalStatistics.trend?.let { trend ->
                InfoRow("总支出趋势", trendLabel(trend.totalExpense))
                InfoRow("平均单笔趋势", trendLabel(trend.averageExpense))
            }
            ai?.trendAnalysis?.let { analysis ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Text(
                        text = analysis,
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun SavingsPanel(ai: MonthlyAiAnalysis?) {
    val savings = ai?.potentialSavings
    if (savings == null) {
        MessagePanel("暂无可靠估算区间", "证据不足时不会强行估算可优化金额。")
        return
    }
    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(34.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = yanHuoColors.incomeSoft,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Savings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = "${formatMoney(savings.minCents)} ～ ${formatMoney(savings.maxCents)}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = savings.explanation,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun SuggestionsPanel(ai: MonthlyAiAnalysis?) {
    val suggestions = ai?.nextMonthSuggestions.orEmpty()
    if (suggestions.isEmpty()) {
        MessagePanel("暂无针对性建议", "生成 AI 分析后会在这里给出具体可执行的下月建议。")
        return
    }
    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for ((index, suggestion) in suggestions.withIndex()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Surface(
                        modifier = Modifier.size(22.dp),
                        shape = CircleShape,
                        color = yanHuoColors.incomeSoft,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = (index + 1).toString(),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Text(
                        text = suggestion,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (ai?.positiveObservations?.isNotEmpty() == true) {
                HairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                Text("做得不错", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                for (observation in ai.positiveObservations) {
                    Text("· $observation", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (ai?.dataLimitations?.isNotEmpty() == true) {
                HairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                Text("数据限制", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                for (limitation in ai.dataLimitations) {
                    Text(
                        text = "· $limitation",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightPanel(
    title: String,
    description: String,
    evidence: String,
    emphasized: Boolean,
) {
    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (title.isNotBlank()) {
                        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    }
                    if (emphasized) {
                        StatusPill("重点", positive = true)
                    }
                }
                if (description.isNotBlank()) {
                    Text(description, style = MaterialTheme.typography.bodyMedium)
                }
                if (evidence.isNotBlank()) {
                    Text(
                        text = "依据：$evidence",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactInsight(insight: AiInsight) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (insight.title.isNotBlank()) Text(insight.title, style = MaterialTheme.typography.titleSmall)
            if (insight.description.isNotBlank()) Text(insight.description, style = MaterialTheme.typography.bodySmall)
            if (insight.evidence.isNotBlank()) {
                Text(
                    text = "依据：${insight.evidence}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = value,
            color = valueColor,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
private fun MessagePanel(title: String, description: String) {
    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun trendLabel(value: String): String {
    return when (value) {
        "up" -> "上涨"
        "down" -> "下降"
        "stable" -> "基本稳定"
        else -> "数据不足"
    }
}
