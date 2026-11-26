package com.yanhuozhang.offline.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yanhuozhang.offline.core.AnalyticsCalculator
import com.yanhuozhang.offline.core.CategoryExpense
import com.yanhuozhang.offline.core.DashboardSummary
import com.yanhuozhang.offline.core.DefaultCategories
import com.yanhuozhang.offline.core.EventSource
import com.yanhuozhang.offline.core.LedgerTime
import com.yanhuozhang.offline.core.MonthlyTrendPoint
import com.yanhuozhang.offline.core.PaymentChannel
import com.yanhuozhang.offline.core.StatisticsCalculator
import com.yanhuozhang.offline.core.StatisticsEffect
import com.yanhuozhang.offline.core.StatisticsEntry
import com.yanhuozhang.offline.core.TransactionDirection
import com.yanhuozhang.offline.data.CategoryEntity
import com.yanhuozhang.offline.data.LedgerInput
import com.yanhuozhang.offline.data.LedgerRecordEntity
import com.yanhuozhang.offline.data.LedgerStatus
import com.yanhuozhang.offline.data.MonthlyAnalysisReportEntity
import com.yanhuozhang.offline.data.PersonalRuleInput
import com.yanhuozhang.offline.data.TransactionEventEntity
import com.yanhuozhang.offline.ui.theme.moneyColors
import com.yanhuozhang.offline.ui.theme.yanHuoColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.max

private val ListBottomSpace = 16.dp

// ===========================================================================
// 首页
// ===========================================================================

@Composable
fun HomeScreen(
    uiState: MainUiState,
    selectedMonth: YearMonth = LedgerTime.currentMonth(),
    modifier: Modifier = Modifier,
    onOpenPending: () -> Unit,
    onOpenLedger: () -> Unit,
    onEditRecord: (Long) -> Unit,
) {
    val appearState = rememberAppearAnimationState()
    val pendingCount = uiState.pendingEvents.size
    val unclassifiedCount = uiState.unclassifiedCount
    val currentMonth = remember { LedgerTime.currentMonth() }
    val isCurrentMonth = selectedMonth == currentMonth

    val summary = remember(uiState.records, uiState.dashboard, selectedMonth, pendingCount) {
        if (isCurrentMonth) {
            uiState.dashboard
        } else {
            val monthAnchor = selectedMonth.atDay(1).atStartOfDay(LedgerTime.zone)
            AnalyticsCalculator.dashboard(uiState.records, pendingCount, monthAnchor)
        }
    }
    val categoryRanking = remember(uiState.records, uiState.categoryRanking, selectedMonth) {
        if (isCurrentMonth) {
            uiState.categoryRanking
        } else {
            val monthAnchor = selectedMonth.atDay(1).atStartOfDay(LedgerTime.zone)
            AnalyticsCalculator.categoryRanking(uiState.records, monthAnchor)
        }
    }
    val displayRecords = remember(uiState.records, selectedMonth, isCurrentMonth) {
        if (isCurrentMonth) {
            uiState.records.take(10)
        } else {
            val zone = LedgerTime.zone
            uiState.records.filter { record ->
                YearMonth.from(Instant.ofEpochMilli(record.transactionTimeMillis).atZone(zone)) == selectedMonth
            }.take(10)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = YanHuoDimens.ScreenPadding,
            end = YanHuoDimens.ScreenPadding,
            top = 4.dp,
            bottom = ListBottomSpace,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "hero") {
            FadeSlideIn(key = "hero", state = appearState) {
                HeroOverviewCard(
                    selectedMonth = selectedMonth,
                    isCurrentMonth = isCurrentMonth,
                    summary = summary,
                    todayExpenseCents = uiState.dashboard.todayExpenseCents,
                    categoryRanking = categoryRanking,
                    categories = uiState.categories,
                )
            }
        }
        if (pendingCount > 0 || unclassifiedCount > 0) {
            item(key = "action-strip") {
                FadeSlideIn(key = "action-strip", state = appearState, delayMillis = 35) {
                    HomeAttentionStrip(
                        pendingCount = pendingCount,
                        unclassifiedCount = unclassifiedCount,
                        onOpenPending = onOpenPending,
                        onOpenLedger = onOpenLedger,
                    )
                }
            }
        }
        item(key = "recent-header") {
            SectionHeader(
                title = if (isCurrentMonth) "最近账单" else "${selectedMonth.monthValue}月账单",
                modifier = Modifier.padding(top = 2.dp),
                action = {
                    if (uiState.records.isNotEmpty()) {
                        TextButton(onClick = onOpenLedger) {
                            Text("全部", color = yanHuoColors.brandPrimary)
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = yanHuoColors.brandPrimary,
                            )
                        }
                    }
                },
            )
        }
        if (displayRecords.isEmpty()) {
            item(key = "recent-empty") {
                EmptyHint(
                    title = if (isCurrentMonth) "还没有账单" else "${selectedMonth.monthValue}月暂无账单",
                    description = "点底部中间的 ＋ 记下第一笔，或等微信支付自动入账。",
                )
            }
        } else {
            item(key = "recent-list") {
                FadeSlideIn(key = "recent-list", state = appearState, delayMillis = 65) {
                    RecordGroupPanel(
                        records = displayRecords,
                        categories = uiState.categories,
                        onEditRecord = onEditRecord,
                    )
                }
            }
        }
    }
}

/**
 * 一体化主视觉总览卡片（Hero Overview Card）：
 * - 22.dp 圆角微渐变白卡 + 1.dp 细描边与轻柔阴影
 * - 上半区：左侧核心大金额（FormattedAmountText），右上角柔和胶囊显示今日支出
 * - 中部：6.dp 圆角分类构成色带（零数据时显示柔和底轨）
 * - 下半区：卡片内嵌两个并排 BgSubtle（12.dp 圆角）次级数据块展示本月收入与本月结余
 */
@Composable
private fun HeroOverviewCard(
    selectedMonth: YearMonth,
    isCurrentMonth: Boolean,
    summary: DashboardSummary,
    todayExpenseCents: Long,
    categoryRanking: List<CategoryExpense>,
    categories: List<CategoryEntity>,
) {
    val extended = yanHuoColors
    val darkTheme = isSystemInDarkTheme()
    val cardGradient = if (darkTheme) {
        listOf(Color(0xFF1E293B), Color(0xFF192438))
    } else {
        listOf(Color.White, Color(0xFFF8FAFF))
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = extended.bgSurface,
        shadowElevation = 2.dp,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, extended.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(cardGradient))
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 上半区：左侧大金额 + 右上角今日支出胶囊
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isCurrentMonth) "本月支出" else "${selectedMonth.monthValue}月支出",
                        color = extended.textSecondary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    AnimatedAmountText(
                        cents = summary.monthExpenseCents,
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp, lineHeight = 40.sp),
                        color = extended.textPrimary,
                        symbolScale = 0.62f,
                        decimalScale = 0.72f,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = extended.brandContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "今日支出",
                            color = extended.brandPrimary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        FormattedAmountText(
                            cents = todayExpenseCents,
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.brandPrimary,
                            symbolScale = 0.76f,
                            decimalScale = 0.80f,
                        )
                    }
                }
            }

            // 中部：6.dp 圆角分类构成色带（零数据时显示柔和底轨）
            CategoryCompositionStrip(
                ranking = categoryRanking,
                categories = categories,
                height = 6.dp,
            )

            // 下半区：并排内嵌 BgSubtle（12.dp 圆角）次级数据块
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HeroSubMetricTile(
                    label = if (isCurrentMonth) "本月收入" else "${selectedMonth.monthValue}月收入",
                    cents = summary.monthIncomeCents,
                    dotColor = moneyColors.income,
                    valueColor = moneyColors.income,
                    showPlus = summary.monthIncomeCents > 0L,
                    modifier = Modifier.weight(1f),
                )
                val balanceNegative = summary.monthBalanceCents < 0L
                HeroSubMetricTile(
                    label = if (isCurrentMonth) "本月结余" else "${selectedMonth.monthValue}月结余",
                    cents = summary.monthBalanceCents,
                    dotColor = if (balanceNegative) moneyColors.expenseAccent else extended.brandPrimary,
                    valueColor = if (balanceNegative) moneyColors.expenseAccent else extended.textPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HeroSubMetricTile(
    label: String,
    cents: Long,
    dotColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier,
    showPlus: Boolean = false,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = yanHuoColors.bgSubtle,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = label,
                    color = yanHuoColors.textSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
            AnimatedAmountText(
                cents = cents,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                color = valueColor,
                showPlusSign = showPlus,
                symbolScale = 0.64f,
                decimalScale = 0.74f,
            )
        }
    }
}

/** 彩色分类构成色带：按当月分类占比拼接对应分类语义色段，零数据时显示柔和底轨。 */
@Composable
internal fun CategoryCompositionStrip(
    ranking: List<CategoryExpense>,
    categories: List<CategoryEntity>,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 6.dp,
) {
    val darkTheme = isSystemInDarkTheme()
    val positiveItems = ranking.filter { it.expenseCents > 0L }
    val total = positiveItems.sumOf { it.expenseCents }

    if (total <= 0L) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(CircleShape)
                .background(yanHuoColors.emptyTrack),
        )
        return
    }

    val segments = positiveItems.map { item ->
        val category = categories.firstOrNull { it.id == item.categoryId }
        val visual = CategoryVisuals.resolve(
            name = category?.name,
            colorHex = category?.colorHex,
            darkTheme = darkTheme,
        )
        visual.iconColor to (item.expenseCents.toFloat() / total.toFloat()).coerceAtLeast(0.02f)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(yanHuoColors.emptyTrack),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for ((color, weight) in segments) {
            Box(
                modifier = Modifier
                    .weight(weight)
                    .fillMaxHeight()
                    .background(color),
            )
        }
    }
}

@Composable
private fun HomeAttentionStrip(
    pendingCount: Int,
    unclassifiedCount: Int,
    onOpenPending: () -> Unit,
    onOpenLedger: () -> Unit,
) {
    val extended = yanHuoColors
    val focusPending = pendingCount > 0
    val title = when {
        pendingCount > 0 && unclassifiedCount > 0 ->
            "$pendingCount 笔待确认 · $unclassifiedCount 笔未分类"
        pendingCount > 0 -> "有 $pendingCount 笔交易待确认"
        else -> "有 $unclassifiedCount 笔账单待分类"
    }
    YanHuoActionPanel(
        onClick = if (focusPending) onOpenPending else onOpenLedger,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(12.dp),
                color = extended.warningSoft,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = extended.warningAccent,
                    )
                }
            }
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            StatusPill(
                text = if (focusPending) "去核对" else "去整理",
                positive = false,
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ===========================================================================
// 账单
// ===========================================================================

@Composable
fun LedgerScreen(
    records: List<LedgerRecordEntity>,
    categories: List<CategoryEntity>,
    modifier: Modifier = Modifier,
    onEditRecord: (Long) -> Unit,
) {
    var selectedMonth by remember { mutableStateOf(LedgerTime.currentMonth()) }
    var searchText by remember { mutableStateOf("") }
    var filterExpanded by remember { mutableStateOf(false) }
    var paymentFilter by remember { mutableStateOf<PaymentChannel?>(null) }
    val appearState = rememberAppearAnimationState()
    val zone = LedgerTime.zone
    val categoryNamesById = remember(categories) {
        categories.associate { category -> category.id to category.name }
    }

    val monthRecords = records.filter { record ->
        YearMonth.from(Instant.ofEpochMilli(record.transactionTimeMillis).atZone(zone)) == selectedMonth
    }
    val filtered = monthRecords.filter { record ->
        val categoryName = record.categoryId?.let { id -> categoryNamesById[id] }.orEmpty()
        val textMatches = searchText.isBlank() ||
            record.note.contains(searchText, ignoreCase = true) ||
            record.counterparty.orEmpty().contains(searchText, ignoreCase = true) ||
            categoryName.contains(searchText, ignoreCase = true)
        textMatches && (paymentFilter == null || record.paymentChannel == paymentFilter)
    }
    val grouped = filtered.groupBy { record ->
        Instant.ofEpochMilli(record.transactionTimeMillis).atZone(zone).toLocalDate()
    }.toSortedMap(compareByDescending { date -> date })

    val monthTotals = remember(monthRecords) {
        StatisticsCalculator.calculate(monthRecords.toStatisticsEntries()).let { totals ->
            totals.incomeCents to totals.expenseCents
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = YanHuoDimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 独立紧凑搜索栏（彻底与月份切换卡解耦）
        CompactSearchBar(
            value = searchText,
            onValueChange = { searchText = it },
            placeholder = "搜索商家、分类或备注...",
            filterActive = filterExpanded || paymentFilter != null,
            onToggleFilter = { filterExpanded = !filterExpanded },
        )

        AnimatedVisibility(
            visible = filterExpanded || paymentFilter != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterPill(
                    label = "全部渠道",
                    selected = paymentFilter == null,
                    onClick = { paymentFilter = null },
                )
                for (channel in PaymentChannel.entries) {
                    FilterPill(
                        label = paymentChannelLabel(channel),
                        selected = paymentFilter == channel,
                        onClick = { paymentFilter = channel },
                    )
                }
            }
        }

        // 严格左右对称月份切换卡
        LedgerMonthBar(
            selectedMonth = selectedMonth,
            monthTotals = monthTotals,
            onPrevious = { selectedMonth = selectedMonth.minusMonths(1) },
            onNext = { selectedMonth = selectedMonth.plusMonths(1) },
        )

        if (grouped.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyHint("本月暂无匹配账单", "切换月份或调整搜索筛选条件试试。")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 2.dp, bottom = ListBottomSpace),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                for ((date, dayRecords) in grouped) {
                    item(key = "day-$date") {
                        FadeSlideIn(key = "day-$date", state = appearState) {
                            DayGroupCard(
                                date = date,
                                records = dayRecords,
                                categories = categories,
                                onEditRecord = onEditRecord,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    filterActive: Boolean,
    onToggleFilter: () -> Unit,
) {
    val extended = yanHuoColors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        shape = RoundedCornerShape(14.dp),
        color = extended.bgSurface,
        border = BorderStroke(1.dp, extended.cardBorder),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = extended.textMuted,
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = extended.textPrimary),
                cursorBrush = SolidColor(extended.brandPrimary),
                modifier = Modifier.weight(1f),
                decorationBox = { innerTextField ->
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = extended.textMuted,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                },
            )
            if (value.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { onValueChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清除搜索",
                        modifier = Modifier.size(16.dp),
                        tint = extended.textSecondary,
                    )
                }
            }
            Surface(
                onClick = onToggleFilter,
                modifier = Modifier.size(32.dp),
                shape = RoundedCornerShape(10.dp),
                color = if (filterActive) extended.brandContainer else extended.bgSubtle,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "按渠道筛选",
                        modifier = Modifier.size(17.dp),
                        tint = if (filterActive) extended.brandPrimary else extended.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val extended = yanHuoColors
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) extended.brandContainer else extended.bgSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) extended.brandPrimary.copy(alpha = 0.45f) else extended.cardBorder,
        ),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            color = if (selected) extended.brandPrimary else extended.textSecondary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

/** 按日聚合卡片：16.dp 圆角白底分组卡，内置紧凑页眉与当日收支汇总，内部行高收敛至 58–62.dp。 */
@Composable
private fun DayGroupCard(
    date: LocalDate,
    records: List<LedgerRecordEntity>,
    categories: List<CategoryEntity>,
    onEditRecord: (Long) -> Unit,
) {
    val totals = remember(records) {
        StatisticsCalculator.calculate(records.toStatisticsEntries())
    }
    GroupedCard(shape = RoundedCornerShape(16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(yanHuoColors.bgSubtle)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = dayHeaderLabel(date),
                color = yanHuoColors.textSecondary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (totals.incomeCents > 0L) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "收",
                            color = yanHuoColors.textMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        FormattedAmountText(
                            cents = totals.incomeCents,
                            style = MaterialTheme.typography.labelMedium,
                            color = moneyColors.income,
                            symbolScale = 0.78f,
                            decimalScale = 0.82f,
                        )
                    }
                }
                if (totals.expenseCents > 0L || totals.incomeCents == 0L) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "支",
                            color = yanHuoColors.textMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        FormattedAmountText(
                            cents = totals.expenseCents,
                            style = MaterialTheme.typography.labelMedium,
                            color = moneyColors.expense,
                            symbolScale = 0.78f,
                            decimalScale = 0.82f,
                        )
                    }
                }
            }
        }
        HairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
        records.forEachIndexed { index, record ->
            RecordRow(
                record = record,
                categories = categories,
                onClick = { onEditRecord(record.id) },
            )
            if (index != records.lastIndex) {
                HairlineDivider(startIndent = 64.dp, endIndent = 16.dp)
            }
        }
    }
}

/** 严格对称月份切换卡：左 <、中（居中显示月份与紧凑收支汇总）、右 >。 */
@Composable
private fun LedgerMonthBar(
    selectedMonth: YearMonth,
    monthTotals: Pair<Long, Long>,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val (income, expense) = monthTotals
    YanHuoPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircleIconButton(Icons.Rounded.ChevronLeft, "上个月", onPrevious)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "${selectedMonth.year}年${selectedMonth.monthValue}月",
                    style = MaterialTheme.typography.titleMedium,
                    color = yanHuoColors.textPrimary,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "收",
                            color = yanHuoColors.textSecondary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        FormattedAmountText(
                            cents = income,
                            style = MaterialTheme.typography.labelMedium,
                            color = moneyColors.income,
                            symbolScale = 0.78f,
                            decimalScale = 0.82f,
                        )
                    }
                    Text(
                        text = "·",
                        color = yanHuoColors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "支",
                            color = yanHuoColors.textSecondary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        FormattedAmountText(
                            cents = expense,
                            style = MaterialTheme.typography.labelMedium,
                            color = moneyColors.expense,
                            symbolScale = 0.78f,
                            decimalScale = 0.82f,
                        )
                    }
                }
            }
            CircleIconButton(Icons.Rounded.ChevronRight, "下个月", onNext)
        }
    }
}

@Composable
private fun CircleIconButton(
    imageVector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    val extended = yanHuoColors
    Surface(
        onClick = onClick,
        modifier = Modifier.size(36.dp),
        shape = CircleShape,
        color = if (highlighted) extended.brandPrimary else extended.bgSubtle,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                modifier = Modifier.size(19.dp),
                tint = if (highlighted) Color.White else extended.textSecondary,
            )
        }
    }
}

// ===========================================================================
// 待确认
// ===========================================================================

@Composable
fun PendingScreen(
    events: List<TransactionEventEntity>,
    records: List<LedgerRecordEntity>,
    categories: List<CategoryEntity>,
    modifier: Modifier = Modifier,
    onConfirm: (Long, LedgerInput, PersonalRuleInput?) -> Unit,
    onMerge: (Long, Long) -> Unit,
    onIgnore: (Long) -> Unit,
    onOpenSettings: () -> Unit = {},
    onQuickAdd: () -> Unit = {},
) {
    var confirmEvent by remember { mutableStateOf<TransactionEventEntity?>(null) }
    var mergeEvent by remember { mutableStateOf<TransactionEventEntity?>(null) }
    var ignoreEvent by remember { mutableStateOf<TransactionEventEntity?>(null) }
    val appearState = rememberAppearAnimationState()

    if (events.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(YanHuoDimens.ScreenPadding),
            contentAlignment = Alignment.Center,
        ) {
            PendingEmptyIllustrationCard(
                onQuickAdd = onQuickAdd,
                onOpenSettings = onOpenSettings,
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = YanHuoDimens.ScreenPadding,
                end = YanHuoDimens.ScreenPadding,
                top = 2.dp,
                bottom = ListBottomSpace,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "pending-hint") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Text(
                        text = "待确认事件在核对前不计入收支统计。",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            items(events, key = { event -> event.id }) { event ->
                FadeSlideIn(key = "event-${event.id}", state = appearState) {
                    PendingEventCard(
                        event = event,
                        onConfirm = { confirmEvent = event },
                        onMerge = { mergeEvent = event },
                        onIgnore = { ignoreEvent = event },
                    )
                }
            }
        }
    }

    confirmEvent?.let { event ->
        RecordEditorDialog(
            existing = null,
            pendingEvent = event,
            categories = categories,
            records = records,
            onDismiss = { confirmEvent = null },
            onSave = { input, rule -> onConfirm(event.id, input, rule); confirmEvent = null },
        )
    }
    mergeEvent?.let { event ->
        YanHuoDialog(
            onDismissRequest = { mergeEvent = null },
            title = "合并到已有账单",
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "选择一笔已有账单，将当前事件关联进去。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    LazyColumn(modifier = Modifier.height(300.dp)) {
                        items(records.take(50), key = { record -> record.id }) { record ->
                            val label = record.counterparty?.takeIf { it.isNotBlank() }
                                ?: record.note.takeIf { it.isNotBlank() }
                                ?: "无备注"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onMerge(event.id, record.id)
                                        mergeEvent = null
                                    }
                                    .padding(horizontal = 10.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = label,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                AmountText(
                                    cents = record.amountCents,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            HairlineDivider(startIndent = 10.dp, endIndent = 10.dp)
                        }
                    }
                }
            },
            actions = {
                TextButton(onClick = { mergeEvent = null }) { Text("取消") }
            },
        )
    }
    ignoreEvent?.let { event ->
        YanHuoDialog(
            onDismissRequest = { ignoreEvent = null },
            title = "忽略这个事件？",
            content = {
                Text(
                    text = "忽略后，同一来源事件再次出现时不会重新入账。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            actions = {
                TextButton(onClick = { ignoreEvent = null }) { Text("取消") }
                Button(onClick = { onIgnore(event.id); ignoreEvent = null }) { Text("忽略") }
            },
        )
    }
}

@Composable
private fun PendingEventCard(
    event: TransactionEventEntity,
    onConfirm: () -> Unit,
    onMerge: () -> Unit,
    onIgnore: () -> Unit,
) {
    val timeText = remember(event.observedAtMillis) {
        shortDateTimeFormatter.format(
            Instant.ofEpochMilli(event.observedAtMillis).atZone(LedgerTime.zone),
        )
    }
    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(sourceLabel(event.source), positive = true)
                    Text(
                        text = timeText,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (event.amountCents != null) {
                    AmountText(
                        cents = event.amountCents,
                        style = MaterialTheme.typography.headlineSmall,
                        symbolScale = 0.64f,
                    )
                } else {
                    Text(
                        text = "金额未知",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (!event.counterparty.isNullOrBlank()) {
                Text(
                    text = event.counterparty,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Text(
                    text = event.rawText.take(140),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f).height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("确认入账", style = MaterialTheme.typography.labelLarge)
                }
                FilledTonalButton(
                    onClick = onMerge,
                    modifier = Modifier.height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.CallMerge,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("合并", style = MaterialTheme.typography.labelLarge)
                }
                FilledTonalButton(
                    onClick = onIgnore,
                    modifier = Modifier.height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("忽略", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/**
 * 「待确认」空状态轻插画卡片：
 * 使用 Compose Canvas 绘制双色调层叠票据 + 核对盾牌插画（72.dp 柔和光晕底），
 * 搭配主副文案与快捷引导胶囊按钮（截图记一笔 / 自动记账设置）。
 */
@Composable
private fun PendingEmptyIllustrationCard(
    onQuickAdd: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val extended = yanHuoColors
    val incomeColor = moneyColors.income

    YanHuoPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 72.dp 柔和光晕底 + 双色调层叠票据与核对盾牌 Canvas 轻插画
            Box(
                modifier = Modifier.size(88.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(88.dp)) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val haloRadius = 36.dp.toPx()

                    // 72.dp 柔和径向光晕底
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                extended.brandContainer,
                                extended.brandPrimary.copy(alpha = 0.06f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = haloRadius * 1.18f,
                        ),
                        radius = haloRadius * 1.18f,
                        center = center,
                    )

                    // 后层票据（微偏左上的淡靛蓝卡片）
                    val backLeft = size.width * 0.20f
                    val backTop = size.height * 0.17f
                    val cardW = size.width * 0.44f
                    val cardH = size.height * 0.50f
                    drawRoundRect(
                        color = extended.brandPrimary.copy(alpha = 0.16f),
                        topLeft = Offset(backLeft, backTop),
                        size = Size(cardW, cardH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )

                    // 前层主票据（纯白卡片 + 品牌靛蓝细描边）
                    val frontLeft = size.width * 0.27f
                    val frontTop = size.height * 0.23f
                    drawRoundRect(
                        color = extended.bgSurface,
                        topLeft = Offset(frontLeft, frontTop),
                        size = Size(cardW, cardH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )
                    drawRoundRect(
                        color = extended.brandPrimary.copy(alpha = 0.55f),
                        topLeft = Offset(frontLeft, frontTop),
                        size = Size(cardW, cardH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 1.6.dp.toPx()),
                    )

                    // 票据文字骨架线条
                    val lineStart = frontLeft + 8.dp.toPx()
                    val lineStroke = 2.4.dp.toPx()
                    drawLine(
                        color = extended.brandPrimary.copy(alpha = 0.72f),
                        start = Offset(lineStart, frontTop + 13.dp.toPx()),
                        end = Offset(frontLeft + cardW - 10.dp.toPx(), frontTop + 13.dp.toPx()),
                        strokeWidth = lineStroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = extended.textMuted.copy(alpha = 0.48f),
                        start = Offset(lineStart, frontTop + 22.dp.toPx()),
                        end = Offset(frontLeft + cardW - 15.dp.toPx(), frontTop + 22.dp.toPx()),
                        strokeWidth = lineStroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = extended.textMuted.copy(alpha = 0.32f),
                        start = Offset(lineStart, frontTop + 31.dp.toPx()),
                        end = Offset(frontLeft + cardW - 20.dp.toPx(), frontTop + 31.dp.toPx()),
                        strokeWidth = lineStroke,
                        cap = StrokeCap.Round,
                    )

                    // 右下角核对盾牌（翠绿实心 + 白色对勾）
                    val shieldCx = size.width * 0.67f
                    val shieldCy = size.height * 0.64f
                    val sw = 13.dp.toPx()
                    val sh = 15.dp.toPx()
                    val shieldPath = Path().apply {
                        moveTo(shieldCx, shieldCy - sh)
                        lineTo(shieldCx + sw, shieldCy - sh * 0.55f)
                        lineTo(shieldCx + sw, shieldCy + sh * 0.12f)
                        cubicTo(
                            shieldCx + sw,
                            shieldCy + sh * 0.68f,
                            shieldCx + sw * 0.45f,
                            shieldCy + sh * 0.96f,
                            shieldCx,
                            shieldCy + sh,
                        )
                        cubicTo(
                            shieldCx - sw * 0.45f,
                            shieldCy + sh * 0.96f,
                            shieldCx - sw,
                            shieldCy + sh * 0.68f,
                            shieldCx - sw,
                            shieldCy + sh * 0.12f,
                        )
                        lineTo(shieldCx - sw, shieldCy - sh * 0.55f)
                        close()
                    }
                    // 白色外描边防重叠粘连
                    drawPath(
                        path = shieldPath,
                        color = extended.bgSurface,
                        style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round),
                    )
                    drawPath(path = shieldPath, color = incomeColor)

                    val checkPath = Path().apply {
                        moveTo(shieldCx - 4.5.dp.toPx(), shieldCy + 0.2.dp.toPx())
                        lineTo(shieldCx - 1.2.dp.toPx(), shieldCy + 3.6.dp.toPx())
                        lineTo(shieldCx + 5.0.dp.toPx(), shieldCy - 3.2.dp.toPx())
                    }
                    drawPath(
                        path = checkPath,
                        color = Color.White,
                        style = Stroke(
                            width = 2.2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = "全部核对完成",
                    style = MaterialTheme.typography.titleLarge,
                    color = extended.textPrimary,
                )
                Text(
                    text = "自动识别到转账、红包、退款或歧义交易时，会在这里等你确认。",
                    textAlign = TextAlign.Center,
                    color = extended.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onQuickAdd,
                    shape = CircleShape,
                    color = extended.brandContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = extended.brandPrimary,
                        )
                        Text(
                            text = "截图记一笔",
                            color = extended.brandPrimary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                Surface(
                    onClick = onOpenSettings,
                    shape = CircleShape,
                    color = extended.bgSubtle,
                    border = BorderStroke(1.dp, extended.cardBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = extended.textSecondary,
                        )
                        Text(
                            text = "自动记账设置",
                            color = extended.textSecondary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

// ===========================================================================
// 统计
// ===========================================================================

@Composable
fun StatisticsScreen(
    uiState: MainUiState,
    selectedMonth: YearMonth = LedgerTime.currentMonth(),
    analysisCard: MonthlyAnalysisCardState,
    modifier: Modifier = Modifier,
    onAnalyzeCurrentMonth: () -> Unit,
    onOpenMonthlyAnalysis: () -> Unit,
) {
    val appearState = rememberAppearAnimationState()
    val currentMonth = remember { LedgerTime.currentMonth() }
    val isCurrentMonth = selectedMonth == currentMonth

    val monthDashboard = remember(uiState.records, uiState.dashboard, uiState.pendingEvents.size, selectedMonth) {
        if (isCurrentMonth) {
            uiState.dashboard
        } else {
            val anchor = selectedMonth.atDay(1).atStartOfDay(LedgerTime.zone)
            AnalyticsCalculator.dashboard(uiState.records, uiState.pendingEvents.size, anchor)
        }
    }
    val monthTrend = remember(uiState.records, uiState.trend, selectedMonth) {
        if (isCurrentMonth) {
            uiState.trend
        } else {
            val anchor = selectedMonth.atDay(1).atStartOfDay(LedgerTime.zone)
            AnalyticsCalculator.sixMonthTrend(uiState.records, anchor)
        }
    }
    val monthCategoryRanking = remember(uiState.records, uiState.categoryRanking, selectedMonth) {
        if (isCurrentMonth) {
            uiState.categoryRanking
        } else {
            val anchor = selectedMonth.atDay(1).atStartOfDay(LedgerTime.zone)
            AnalyticsCalculator.categoryRanking(uiState.records, anchor)
        }
    }
    // 计算当月各分类的支出笔数（仅用于消费结构排行展示，不改动统计金额口径）
    val categoryOrderCounts = remember(uiState.records, selectedMonth) {
        val zone = LedgerTime.zone
        val start = selectedMonth.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = selectedMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        uiState.records
            .filter { record ->
                record.status == LedgerStatus.ACTIVE &&
                    record.statisticsTimeMillis >= start &&
                    record.statisticsTimeMillis < end &&
                    record.statisticsEffect == StatisticsEffect.ADD_EXPENSE
            }
            .groupingBy { record -> record.categoryId }
            .eachCount()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = YanHuoDimens.ScreenPadding,
            end = YanHuoDimens.ScreenPadding,
            top = 4.dp,
            bottom = ListBottomSpace,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "stats-overview") {
            FadeSlideIn(key = "stats-overview", state = appearState) {
                MonthlyStatsOverviewCard(
                    selectedMonth = selectedMonth,
                    summary = monthDashboard,
                    categoryRanking = monthCategoryRanking,
                    categories = uiState.categories,
                )
            }
        }
        item(key = "trend") {
            FadeSlideIn(key = "trend", state = appearState, delayMillis = 35) {
                YanHuoPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    InteractiveTrendChart(
                        points = monthTrend,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }
            }
        }
        item(key = "category-header") {
            SectionHeader(
                title = "消费结构",
                subtitle = if (monthCategoryRanking.isNotEmpty()) "点按分类高亮占比" else null,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (monthCategoryRanking.isEmpty()) {
            item(key = "category-empty") {
                EmptyHint(
                    title = "${selectedMonth.monthValue}月还没有支出",
                    description = "产生支出账单后会在这里展示分类消费结构与排行。",
                )
            }
        } else {
            item(key = "category-breakdown") {
                FadeSlideIn(key = "category-breakdown", state = appearState, delayMillis = 65) {
                    InteractiveCategoryBreakdownPanel(
                        items = monthCategoryRanking,
                        categories = uiState.categories,
                        countsByCategoryId = categoryOrderCounts,
                    )
                }
            }
        }
        item(key = "analysis-header") {
            SectionHeader("DeepSeek 月度分析", modifier = Modifier.padding(top = 2.dp))
        }
        item(key = "analysis") {
            MonthlyAnalysisCard(
                report = analysisCard.latestReport,
                deepSeekEnabled = uiState.settings.deepSeekReady,
                hasCurrentMonthExpense = uiState.categoryRanking.isNotEmpty(),
                running = analysisCard.running,
                onAnalyzeCurrentMonth = onAnalyzeCurrentMonth,
                onOpenMonthlyAnalysis = onOpenMonthlyAnalysis,
            )
        }
    }
}

/** 统计页概览卡：顶部总支出 + 日均胶囊，中部 8.dp 彩色分类构成比例条，底部收入与结余内嵌槽位。 */
@Composable
private fun MonthlyStatsOverviewCard(
    selectedMonth: YearMonth,
    summary: DashboardSummary,
    categoryRanking: List<CategoryExpense>,
    categories: List<CategoryEntity>,
) {
    val today = remember { LedgerTime.today() }
    val currentMonth = remember { LedgerTime.currentMonth() }
    val elapsedDays = if (selectedMonth == currentMonth) {
        max(1, today.dayOfMonth)
    } else {
        selectedMonth.lengthOfMonth()
    }
    val dailyAvgCents = summary.monthExpenseCents / elapsedDays
    val extended = yanHuoColors

    YanHuoPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${selectedMonth.monthValue}月总支出",
                        color = extended.textSecondary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    AnimatedAmountText(
                        cents = summary.monthExpenseCents,
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp, lineHeight = 36.sp),
                        color = extended.textPrimary,
                        symbolScale = 0.62f,
                        decimalScale = 0.72f,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = extended.brandContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "日均",
                            color = extended.brandPrimary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        FormattedAmountText(
                            cents = dailyAvgCents,
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.brandPrimary,
                            symbolScale = 0.78f,
                            decimalScale = 0.80f,
                        )
                    }
                }
            }

            // 8.dp 彩色分类构成比例条（替代突兀纯黑粗线，零数据时显示柔和底轨）
            CategoryCompositionStrip(
                ranking = categoryRanking,
                categories = categories,
                height = 8.dp,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HeroSubMetricTile(
                    label = "${selectedMonth.monthValue}月收入",
                    cents = summary.monthIncomeCents,
                    dotColor = moneyColors.income,
                    valueColor = moneyColors.income,
                    showPlus = summary.monthIncomeCents > 0L,
                    modifier = Modifier.weight(1f),
                )
                val balanceNegative = summary.monthBalanceCents < 0L
                HeroSubMetricTile(
                    label = "${selectedMonth.monthValue}月结余",
                    cents = summary.monthBalanceCents,
                    dotColor = if (balanceNegative) moneyColors.expenseAccent else extended.brandPrimary,
                    valueColor = if (balanceNegative) moneyColors.expenseAccent else extended.textPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun InteractiveCategoryBreakdownPanel(
    items: List<CategoryExpense>,
    categories: List<CategoryEntity>,
    countsByCategoryId: Map<Long?, Int>,
) {
    val darkTheme = isSystemInDarkTheme()
    val slices = items
        .filter { item -> item.expenseCents > 0 }
        .map { item ->
            val category = categories.firstOrNull { candidate -> candidate.id == item.categoryId }
            val visual = CategoryVisuals.resolve(
                name = category?.name,
                colorHex = category?.colorHex,
                darkTheme = darkTheme,
            )
            CategorySlice(
                categoryId = item.categoryId,
                name = category?.name ?: DefaultCategories.UNCATEGORIZED_NAME,
                expenseCents = item.expenseCents,
                orderCount = countsByCategoryId[item.categoryId] ?: 0,
                style = categoryStyleOf(category).copy(color = visual.iconColor),
                category = category,
            )
        }
    if (slices.isEmpty()) {
        EmptyHint("本月还没有支出", "产生支出账单后会显示分类占比。")
        return
    }
    val total = slices.sumOf { slice -> slice.expenseCents }
    var selectedCategoryId by remember(slices) { mutableStateOf<Long?>(null) }
    var selectedUnknown by remember(slices) { mutableStateOf(false) }

    val selectedSlice = when {
        selectedUnknown -> slices.firstOrNull { slice -> slice.categoryId == null }
        selectedCategoryId != null -> slices.firstOrNull { slice -> slice.categoryId == selectedCategoryId }
        else -> null
    }

    YanHuoPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            InteractiveCategoryDonut(
                slices = slices,
                total = total,
                selectedSlice = selectedSlice,
                onClearSelection = {
                    selectedCategoryId = null
                    selectedUnknown = false
                },
            )
            Column(modifier = Modifier.fillMaxWidth()) {
                for ((index, slice) in slices.withIndex()) {
                    val isSelected = selectedSlice != null &&
                        selectedSlice.categoryId == slice.categoryId &&
                        selectedSlice.name == slice.name
                    CategoryBreakdownRow(
                        slice = slice,
                        fraction = slice.expenseCents.toFloat() / total.toFloat(),
                        selected = isSelected,
                        dimmed = selectedSlice != null && !isSelected,
                        onClick = {
                            if (isSelected) {
                                selectedCategoryId = null
                                selectedUnknown = false
                            } else if (slice.categoryId == null) {
                                selectedCategoryId = null
                                selectedUnknown = true
                            } else {
                                selectedUnknown = false
                                selectedCategoryId = slice.categoryId
                            }
                        },
                    )
                    if (index != slices.lastIndex) {
                        HairlineDivider(startIndent = 64.dp, endIndent = 16.dp)
                    }
                }
            }
        }
    }
}

private data class CategorySlice(
    val categoryId: Long?,
    val name: String,
    val expenseCents: Long,
    val orderCount: Int,
    val style: CategoryStyle,
    val category: CategoryEntity?,
)

@Composable
private fun InteractiveCategoryDonut(
    slices: List<CategorySlice>,
    total: Long,
    selectedSlice: CategorySlice?,
    onClearSelection: () -> Unit,
) {
    val trackColor = yanHuoColors.emptyTrack
    val gapDegrees = if (slices.size > 1) 3.2f else 0f

    Box(
        modifier = Modifier
            .size(176.dp)
            .clip(CircleShape)
            .clickable(enabled = selectedSlice != null, onClick = onClearSelection),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(176.dp)) {
            val baseStroke = 20.dp.toPx()
            val selectedStroke = 24.dp.toPx()
            drawCircle(color = trackColor, style = Stroke(width = baseStroke))
            var startAngle = -90f
            for (slice in slices) {
                val sweep = slice.expenseCents.toFloat() / total.toFloat() * 360f
                if (sweep > gapDegrees) {
                    val isSelected = selectedSlice != null &&
                        selectedSlice.categoryId == slice.categoryId &&
                        selectedSlice.name == slice.name
                    val sliceColor = if (selectedSlice == null || isSelected) {
                        slice.style.color
                    } else {
                        slice.style.color.copy(alpha = 0.24f)
                    }
                    drawArc(
                        color = sliceColor,
                        startAngle = startAngle + gapDegrees / 2f,
                        sweepAngle = sweep - gapDegrees,
                        useCenter = false,
                        style = Stroke(
                            width = if (isSelected) selectedStroke else baseStroke,
                            cap = StrokeCap.Round,
                        ),
                    )
                }
                startAngle += sweep
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (selectedSlice != null) {
                val percent = (selectedSlice.expenseCents.toFloat() / total.toFloat() * 100f)
                    .toInt()
                    .coerceAtLeast(1)
                Text(
                    text = selectedSlice.name,
                    color = yanHuoColors.textSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FormattedAmountText(
                    cents = selectedSlice.expenseCents,
                    style = MaterialTheme.typography.titleLarge,
                    symbolScale = 0.62f,
                    decimalScale = 0.72f,
                )
                Text(
                    text = "占比 $percent%",
                    color = selectedSlice.style.color,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            } else {
                Text(
                    text = "总支出",
                    color = yanHuoColors.textSecondary,
                    style = MaterialTheme.typography.labelMedium,
                )
                AnimatedAmountText(
                    cents = total,
                    style = MaterialTheme.typography.headlineSmall,
                    symbolScale = 0.62f,
                    decimalScale = 0.72f,
                )
            }
        }
    }
}

@Composable
private fun CategoryBreakdownRow(
    slice: CategorySlice,
    fraction: Float,
    selected: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
) {
    val percent = (fraction * 100).toInt().coerceAtLeast(1)
    val extended = yanHuoColors
    val rowBg = if (selected) extended.bgSubtle else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryAvatar(
            category = slice.category,
            size = 38.dp,
            inverted = selected,
            dimmed = dimmed,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = slice.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (dimmed) extended.textSecondary else extended.textPrimary,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (slice.orderCount > 0) {
                        Text(
                            text = "${slice.orderCount}笔",
                            color = extended.textMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                FormattedAmountText(
                    cents = slice.expenseCents,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (dimmed) extended.textSecondary else extended.textPrimary,
                    symbolScale = 0.68f,
                    decimalScale = 0.76f,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryProgressBar(
                    fraction = fraction,
                    color = if (dimmed) slice.style.color.copy(alpha = 0.32f) else slice.style.color,
                    modifier = Modifier.weight(1f),
                    height = 6.dp,
                )
                Text(
                    text = "$percent%",
                    color = extended.textSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

/**
 * 近 6 个月趋势图重绘：
 * - 图表区精简高度 144.dp，便于首屏同屏露出下方「消费结构」卡片
 * - ¥0.00 无数据月份绘制 4.dp 高浅灰圆角占位底座短柱 + 极淡水平虚线参考线
 * - 柱体采用顶部 6.dp 圆角胶囊造型（限制最大柱宽 <= 18.dp）
 * - 选中月支出 #3B5BDB，未选中月支出 #CBD5E1，收入 #10B981
 */
@Composable
private fun InteractiveTrendChart(points: List<MonthlyTrendPoint>, modifier: Modifier = Modifier) {
    if (points.isEmpty()) {
        EmptyHint("暂无趋势数据", "记录账单后会显示最近 6 个月的变化。")
        return
    }
    var selectedIndex by remember(points.size) { mutableIntStateOf(points.lastIndex) }
    val safeIndex = selectedIndex.coerceIn(0, points.lastIndex)
    val activePoint = points[safeIndex]

    var animatedIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animatedIn = true }
    val barProgress by animateFloatAsState(
        targetValue = if (animatedIn) 1f else 0f,
        animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
        label = "trendBars",
    )

    val extended = yanHuoColors
    val incomeColor = moneyColors.income
    val selectedExpenseColor = extended.brandPrimary
    val unselectedExpenseColor = extended.unselectedBar
    val placeholderColor = extended.emptyTrack
    val gridColor = extended.cardBorder
    val maxAmount = max(1L, points.maxOf { point -> max(point.incomeCents, point.expenseCents) })

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 卡片标题 + 图例 + 选中月收支摘要
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "近 6 个月趋势",
                style = MaterialTheme.typography.titleMedium,
                color = extended.textPrimary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChartLegend("收入", incomeColor)
                ChartLegend("支出", selectedExpenseColor)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = extended.bgSubtle,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = activePoint.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = extended.textPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ChartLegendValue("收", activePoint.incomeCents, incomeColor)
                    ChartLegendValue("支", activePoint.expenseCents, selectedExpenseColor)
                }
            }
        }

        Canvas(modifier = Modifier.fillMaxWidth().height(144.dp)) {
            val groupWidth = size.width / points.size
            val maxBarWidth = 18.dp.toPx()
            val barWidth = minOf(maxBarWidth, (groupWidth * 0.28f).coerceAtLeast(8.dp.toPx()))
            val barGap = 4.dp.toPx()
            val topPadding = 8.dp.toPx()
            val bottomPadding = 2.dp.toPx()
            val baselineY = size.height - bottomPadding
            val usableHeight = (baselineY - topPadding).coerceAtLeast(1f)
            val placeholderHeight = 4.dp.toPx()
            val topCornerRadius = 6.dp.toPx()
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx()))

            // 极淡水平虚线参考线 + 底线
            for (gridIndex in 0..3) {
                val y = topPadding + usableHeight * gridIndex / 3f
                drawLine(
                    color = if (gridIndex == 3) gridColor else gridColor.copy(alpha = 0.7f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (gridIndex == 3) null else dashEffect,
                )
            }

            fun drawTopRoundedBar(left: Float, height: Float, color: Color, radius: Float) {
                val top = (baselineY - height).coerceAtLeast(topPadding)
                val actualHeight = (baselineY - top).coerceAtLeast(0f)
                if (actualHeight <= 0f) return
                val effectiveRadius = minOf(radius, barWidth / 2f, actualHeight)
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = left,
                            top = top,
                            right = left + barWidth,
                            bottom = baselineY,
                            topLeftCornerRadius = CornerRadius(effectiveRadius, effectiveRadius),
                            topRightCornerRadius = CornerRadius(effectiveRadius, effectiveRadius),
                            bottomLeftCornerRadius = CornerRadius.Zero,
                            bottomRightCornerRadius = CornerRadius.Zero,
                        ),
                    )
                }
                drawPath(path = path, color = color)
            }

            points.forEachIndexed { index, point ->
                val isSelected = index == safeIndex
                val centerX = groupWidth * index + groupWidth / 2f
                val incomeLeft = centerX - barGap / 2f - barWidth
                val expenseLeft = centerX + barGap / 2f

                // 收入柱（无数据时绘制 4.dp 柔和占位短柱）
                if (point.incomeCents > 0L) {
                    val ratio = (point.incomeCents.toFloat() / maxAmount.toFloat()).coerceIn(0f, 1f)
                    val barH = (usableHeight * ratio * barProgress).coerceAtLeast(placeholderHeight)
                    drawTopRoundedBar(
                        left = incomeLeft,
                        height = barH,
                        color = if (isSelected) incomeColor else incomeColor.copy(alpha = 0.45f),
                        radius = topCornerRadius,
                    )
                } else {
                    drawTopRoundedBar(
                        left = incomeLeft,
                        height = placeholderHeight,
                        color = placeholderColor,
                        radius = 3.dp.toPx(),
                    )
                }

                // 支出柱（选中月 BrandPrimary，未选中月 UnselectedBar，无数据 4.dp 占位短柱）
                if (point.expenseCents > 0L) {
                    val ratio = (point.expenseCents.toFloat() / maxAmount.toFloat()).coerceIn(0f, 1f)
                    val barH = (usableHeight * ratio * barProgress).coerceAtLeast(placeholderHeight)
                    drawTopRoundedBar(
                        left = expenseLeft,
                        height = barH,
                        color = if (isSelected) selectedExpenseColor else unselectedExpenseColor,
                        radius = topCornerRadius,
                    )
                } else {
                    drawTopRoundedBar(
                        left = expenseLeft,
                        height = placeholderHeight,
                        color = placeholderColor,
                        radius = 3.dp.toPx(),
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEachIndexed { index, point ->
                val isSelected = index == safeIndex
                Surface(
                    onClick = { selectedIndex = index },
                    modifier = Modifier.weight(1f).padding(horizontal = 2.dp),
                    shape = CircleShape,
                    color = if (isSelected) extended.brandContainer else Color.Transparent,
                ) {
                    Text(
                        text = point.label,
                        modifier = Modifier.padding(vertical = 5.dp),
                        textAlign = TextAlign.Center,
                        color = if (isSelected) extended.brandPrimary else extended.textSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartLegendValue(prefix: String, cents: Long, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = prefix,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
        AmountText(
            cents = cents,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            symbolScale = 0.82f,
        )
    }
}

@Composable
private fun ChartLegend(label: String, color: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun MonthlyAnalysisCard(
    report: MonthlyAnalysisReportEntity?,
    deepSeekEnabled: Boolean,
    hasCurrentMonthExpense: Boolean,
    running: Boolean,
    onAnalyzeCurrentMonth: () -> Unit,
    onOpenMonthlyAnalysis: () -> Unit,
) {
    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(36.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = yanHuoColors.iconTileBg,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = yanHuoColors.iconTileFg,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    val monthTitle = report?.let { item ->
                        runCatching { YearMonth.parse(item.monthKey) }.getOrNull()?.let { ym ->
                            "${ym.year} 年 ${ym.monthValue} 月消费月报"
                        } ?: "${item.monthKey} 消费月报"
                    } ?: "智能消费月报"
                    Text(monthTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (report != null) {
                            val thinkingLabel = if (report.thinkingMode == "enabled") "思考" else "非思考"
                            "${report.model} · $thinkingLabel"
                        } else {
                            "每月最后一天 23:30 自动生成"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            if (report == null) {
                Text(
                    text = "基于本地结构化统计与 DeepSeek，帮你梳理分类结构、商家高频支出与可优化空间。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text(report.summary, style = MaterialTheme.typography.bodyLarge)
                val observations = listOfNotNull(
                    report.observation1,
                    report.observation2,
                    report.observation3,
                )
                for (observation in observations) {
                    Text(
                        text = "· $observation",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                report.lightComment?.let { lightComment ->
                    Surface(
                        color = yanHuoColors.warningSoft,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = lightComment,
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            color = yanHuoColors.warningAccent,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onAnalyzeCurrentMonth,
                    enabled = deepSeekEnabled && hasCurrentMonthExpense && !running,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(if (running) "分析中…" else "立即分析")
                }
                FilledTonalButton(
                    onClick = onOpenMonthlyAnalysis,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("完整月报")
                }
            }
            if (!deepSeekEnabled) {
                Text(
                    text = "如需生成 AI 月报，请先在设置中启用 DeepSeek。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

// ===========================================================================
// 共用账单列表行（商家优先）
// ===========================================================================

@Composable
private fun RecordGroupPanel(
    records: List<LedgerRecordEntity>,
    categories: List<CategoryEntity>,
    onEditRecord: (Long) -> Unit,
) {
    GroupedCard(shape = RoundedCornerShape(16.dp)) {
        records.forEachIndexed { index, record ->
            RecordRow(
                record = record,
                categories = categories,
                onClick = { onEditRecord(record.id) },
            )
            if (index != records.lastIndex) {
                HairlineDivider(startIndent = 64.dp, endIndent = 16.dp)
            }
        }
    }
}

@Composable
private fun RecordRow(
    record: LedgerRecordEntity,
    categories: List<CategoryEntity>,
    onClick: () -> Unit,
) {
    val category = categories.firstOrNull { item -> item.id == record.categoryId }
    val categoryName = category?.name ?: DefaultCategories.UNCATEGORIZED_NAME
    val isIncome = record.direction == TransactionDirection.IN
    val merchant = record.counterparty?.trim().orEmpty()
    val note = record.note.trim()

    // 主标题优先展示商家名，让列表一眼可读；无商家时依次回退备注和分类名。
    val primaryTitle = when {
        merchant.isNotEmpty() -> merchant
        note.isNotEmpty() -> note
        else -> categoryName
    }
    val timeLabel = remember(record.transactionTimeMillis) {
        timeOfDayFormatter.format(
            Instant.ofEpochMilli(record.transactionTimeMillis).atZone(LedgerTime.zone),
        )
    }
    val subtitleParts = buildList {
        if (primaryTitle != categoryName) {
            add(categoryName)
        }
        add(timeLabel)
        add(paymentChannelLabel(record.paymentChannel))
        if (merchant.isNotEmpty() && note.isNotEmpty() && note != merchant) {
            add(note)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryAvatar(category = category, size = 40.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = primaryTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitleParts.joinToString(" · "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        FormattedAmountText(
            cents = if (isIncome) record.amountCents else -record.amountCents,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
            color = if (isIncome) moneyColors.income else moneyColors.expense,
            showPlusSign = true,
            symbolScale = 0.66f,
            decimalScale = 0.74f,
        )
    }
}

@Composable
private fun EmptyHint(title: String, description: String? = null) {
    YanHuoPanel(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Inbox,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (description != null) {
                Text(
                    text = description,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

// ===========================================================================
// 文本工具
// ===========================================================================

private val dayOfMonthFormatter = DateTimeFormatter.ofPattern("M月d日")
private val timeOfDayFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val shortDateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

private fun dayHeaderLabel(date: LocalDate): String {
    val today = LedgerTime.today()
    val dateStr = date.format(dayOfMonthFormatter)
    return when (date) {
        today -> "今天 · $dateStr"
        today.minusDays(1) -> "昨天 · $dateStr"
        else -> "$dateStr · ${weekdayLabel(date.dayOfWeek)}"
    }
}

private fun weekdayLabel(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "周一"
    DayOfWeek.TUESDAY -> "周二"
    DayOfWeek.WEDNESDAY -> "周三"
    DayOfWeek.THURSDAY -> "周四"
    DayOfWeek.FRIDAY -> "周五"
    DayOfWeek.SATURDAY -> "周六"
    DayOfWeek.SUNDAY -> "周日"
}

private fun List<LedgerRecordEntity>.toStatisticsEntries(): List<StatisticsEntry> =
    map { record -> StatisticsEntry(record.amountCents, record.statisticsEffect) }

private fun sourceLabel(source: EventSource): String = when (source) {
    EventSource.WECHAT_NOTIFICATION -> "微信通知"
    EventSource.WECHAT_SMS -> "微信短信"
    EventSource.WECHAT_PAYMENT_PAGE -> "微信支付"
    EventSource.BANK_SMS -> "银行短信"
    EventSource.MANUAL -> "手动"
}
