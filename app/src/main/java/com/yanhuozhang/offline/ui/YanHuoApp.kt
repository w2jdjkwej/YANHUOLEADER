package com.yanhuozhang.offline.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yanhuozhang.offline.core.LedgerTime
import com.yanhuozhang.offline.recognition.ScreenshotRecognitionState
import com.yanhuozhang.offline.system.SystemSettingsIntents
import com.yanhuozhang.offline.ui.theme.yanHuoColors
import kotlinx.coroutines.flow.merge
import java.time.YearMonth

@Composable
fun YanHuoApp() {
    val mainViewModel: MainViewModel = viewModel()
    val editorViewModel: RecordEditorViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel()
    val analysisViewModel: MonthlyAnalysisViewModel = viewModel()
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val screenshotRecognition by editorViewModel.screenshotRecognition.collectAsStateWithLifecycle()
    val sharedScreenshot by editorViewModel.pendingSharedScreenshot.collectAsStateWithLifecycle()
    val navigation = rememberAppNavigation()
    val snackbarHostState = remember { SnackbarHostState() }

    if (!uiState.settings.onboardingCompleted) {
        OnboardingScreen(onComplete = mainViewModel::completeOnboarding)
        return
    }

    LaunchedEffect(Unit) {
        merge(
            mainViewModel.messages,
            editorViewModel.messages,
            settingsViewModel.messages,
            analysisViewModel.messages,
        ).collect { message -> snackbarHostState.showSnackbar(message) }
    }

    LaunchedEffect(sharedScreenshot) {
        val file = sharedScreenshot ?: return@LaunchedEffect
        navigation.openEditor()
        editorViewModel.recognizeSharedScreenshot(file)
    }

    LaunchedEffect(screenshotRecognition) {
        if (screenshotRecognition !is ScreenshotRecognitionState.Idle && navigation.editor == null) {
            navigation.openEditor()
        }
    }

    BackHandler(enabled = navigation.screen != AppScreen.MAIN) { navigation.backToMain() }

    when (navigation.screen) {
        AppScreen.SETTINGS -> SettingsScreen(
            viewModel = settingsViewModel,
            snackbarHostState = snackbarHostState,
            onBack = navigation::backToMain,
        )
        AppScreen.MONTHLY_ANALYSIS -> MonthlyAnalysisScreen(
            viewModel = analysisViewModel,
            snackbarHostState = snackbarHostState,
            onBack = navigation::backToMain,
        )
        AppScreen.MAIN -> {
            MainScaffold(
                uiState = uiState,
                navigation = navigation,
                snackbarHostState = snackbarHostState,
                mainViewModel = mainViewModel,
                analysisViewModel = analysisViewModel,
            )
            navigation.editor?.let { request ->
                key(request.session) {
                    val existingRecord = request.recordId?.let { id ->
                        uiState.records.firstOrNull { record -> record.id == id }
                    }
                    RecordEditorDialog(
                        existing = existingRecord,
                        pendingEvent = null,
                        categories = uiState.categories,
                        records = uiState.records,
                        onDismiss = {
                            editorViewModel.cancelScreenshotRecognition()
                            navigation.closeEditor()
                        },
                        onSave = { input, rule ->
                            val recordId = request.recordId
                            if (recordId == null) {
                                editorViewModel.addRecord(input, rule)
                            } else {
                                editorViewModel.updateRecord(recordId, input, rule)
                            }
                            editorViewModel.cancelScreenshotRecognition()
                            navigation.closeEditor()
                        },
                        onDelete = existingRecord?.let { record ->
                            {
                                mainViewModel.deleteRecord(record.id)
                                editorViewModel.cancelScreenshotRecognition()
                                navigation.closeEditor()
                            }
                        },
                        screenshotRecognition = screenshotRecognition,
                        screenshotRecognitionAvailable = uiState.settings.deepSeekReady,
                        onScreenshotPicked = editorViewModel::recognizeScreenshot,
                        onCancelScreenshotRecognition = editorViewModel::cancelScreenshotRecognition,
                        onScreenshotRecognitionConsumed = editorViewModel::consumeScreenshotRecognition,
                        onOpenSettings = {
                            editorViewModel.cancelScreenshotRecognition()
                            navigation.closeEditor()
                            navigation.open(AppScreen.SETTINGS)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MainScaffold(
    uiState: MainUiState,
    navigation: AppNavigation,
    snackbarHostState: SnackbarHostState,
    mainViewModel: MainViewModel,
    analysisViewModel: MonthlyAnalysisViewModel,
) {
    val context = LocalContext.current
    val permissionHealth by rememberPermissionHealth()
    val analysisCard by analysisViewModel.cardState.collectAsStateWithLifecycle()
    val currentMonth = remember { LedgerTime.currentMonth() }
    var homeMonth by remember { mutableStateOf(currentMonth) }
    var statsMonth by remember { mutableStateOf(currentMonth) }

    val availableMonths = remember(currentMonth) {
        (0L..11L).map { offset -> currentMonth.minusMonths(offset) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            MainHeaderBar(
                tab = navigation.tab,
                homeMonth = homeMonth,
                statsMonth = statsMonth,
                availableMonths = availableMonths,
                onSelectHomeMonth = { homeMonth = it },
                onSelectStatsMonth = { statsMonth = it },
                onOpenSettings = { navigation.open(AppScreen.SETTINGS) },
            )
        },
        bottomBar = {
            FloatingCapsuleBottomBar(
                selectedTab = navigation.tab,
                pendingCount = uiState.pendingEvents.size,
                unclassifiedCount = uiState.unclassifiedCount,
                onSelectTab = { tab -> navigation.tab = tab },
                onAddRecord = { navigation.openEditor() },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (!permissionHealth.paymentPageReaderReady) {
                PermissionAlertStrip(
                    message = permissionHealth.paymentPageReaderDescription,
                    onClick = {
                        SystemSettingsIntents.open(context, SystemSettingsIntents.accessibility())
                    },
                )
            }
            when (navigation.tab) {
                MainTab.HOME -> HomeScreen(
                    uiState = uiState,
                    selectedMonth = homeMonth,
                    modifier = Modifier.weight(1f),
                    onOpenPending = { navigation.tab = MainTab.PENDING },
                    onOpenLedger = { navigation.tab = MainTab.LEDGER },
                    onEditRecord = { id -> navigation.openEditor(id) },
                )
                MainTab.LEDGER -> LedgerScreen(
                    records = uiState.records,
                    categories = uiState.categories,
                    modifier = Modifier.weight(1f),
                    onEditRecord = { id -> navigation.openEditor(id) },
                )
                MainTab.PENDING -> PendingScreen(
                    events = uiState.pendingEvents,
                    records = uiState.records,
                    categories = uiState.categories,
                    modifier = Modifier.weight(1f),
                    onConfirm = mainViewModel::confirmPending,
                    onMerge = mainViewModel::mergePending,
                    onIgnore = mainViewModel::ignorePending,
                    onOpenSettings = { navigation.open(AppScreen.SETTINGS) },
                    onQuickAdd = { navigation.openEditor() },
                )
                MainTab.STATISTICS -> StatisticsScreen(
                    uiState = uiState,
                    selectedMonth = statsMonth,
                    analysisCard = analysisCard,
                    modifier = Modifier.weight(1f),
                    onAnalyzeCurrentMonth = analysisViewModel::analyzeCurrentMonth,
                    onOpenMonthlyAnalysis = { navigation.open(AppScreen.MONTHLY_ANALYSIS) },
                )
            }
        }
    }
}

/**
 * 全局顶栏（已去重）：
 * - 首页：一行紧凑排布（左侧「烟火账」，右侧月份胶囊 + 设置入口）
 * - 账单 / 待确认：纯净标题，无重复设置按钮与冗余副标题
 * - 统计：左侧「统计」，右侧快捷切月胶囊，无重复设置按钮
 */
@Composable
private fun MainHeaderBar(
    tab: MainTab,
    homeMonth: YearMonth,
    statsMonth: YearMonth,
    availableMonths: List<YearMonth>,
    onSelectHomeMonth: (YearMonth) -> Unit,
    onSelectStatsMonth: (YearMonth) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val title = if (tab == MainTab.HOME) "烟火账" else tab.label

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        when (tab) {
            MainTab.HOME -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeaderMonthCapsule(
                        selectedMonth = homeMonth,
                        months = availableMonths,
                        onSelectMonth = onSelectHomeMonth,
                    )
                    Surface(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(38.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, yanHuoColors.cardBorder),
                        shadowElevation = 1.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "设置",
                                modifier = Modifier.size(19.dp),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            MainTab.STATISTICS -> {
                HeaderMonthCapsule(
                    selectedMonth = statsMonth,
                    months = availableMonths,
                    onSelectMonth = onSelectStatsMonth,
                )
            }
            MainTab.LEDGER, MainTab.PENDING -> Unit
        }
    }
}

@Composable
private fun HeaderMonthCapsule(
    selectedMonth: YearMonth,
    months: List<YearMonth>,
    onSelectMonth: (YearMonth) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { expanded = true },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, yanHuoColors.cardBorder),
            shadowElevation = 1.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = yanHuoColors.brandPrimary,
                )
                Text(
                    text = "${selectedMonth.year}年${selectedMonth.monthValue}月",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = "切换月份",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            for (month in months) {
                val isSelected = month == selectedMonth
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "${month.year}年${month.monthValue}月",
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) yanHuoColors.brandPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    onClick = {
                        onSelectMonth(month)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun PermissionAlertStrip(
    message: String,
    onClick: () -> Unit,
) {
    val extended = yanHuoColors
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = YanHuoDimens.ScreenPadding, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        color = extended.warningSoft,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = extended.warningAccent,
            )
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = extended.warningAccent,
                style = MaterialTheme.typography.bodySmall,
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = extended.warningAccent,
            )
        }
    }
}

/**
 * 悬浮胶囊底栏（Floating Capsule Dock）：
 * 92% 轻磨砂白底 + 1.dp 描边 + 柔影；选中 Tab 采用 BrandContainer 胶囊背景配 BrandPrimary；
 * 居中「+」按钮为品牌靛蓝微渐变圆钮（#4F46E5 -> #3B5BDB）配同色柔光晕与按压缩放反馈。
 */
@Composable
private fun FloatingCapsuleBottomBar(
    selectedTab: MainTab,
    pendingCount: Int,
    unclassifiedCount: Int,
    onSelectTab: (MainTab) -> Unit,
    onAddRecord: () -> Unit,
) {
    val extended = yanHuoColors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            shape = RoundedCornerShape(32.dp),
            color = extended.dockContainer,
            border = BorderStroke(1.dp, extended.dockStroke),
            shadowElevation = 8.dp,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DockTabItem(
                    tab = MainTab.HOME,
                    icon = Icons.Rounded.Home,
                    selected = selectedTab == MainTab.HOME,
                    badgeCount = 0,
                    onClick = { onSelectTab(MainTab.HOME) },
                    modifier = Modifier.weight(1f),
                )
                DockTabItem(
                    tab = MainTab.LEDGER,
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    selected = selectedTab == MainTab.LEDGER,
                    badgeCount = unclassifiedCount,
                    onClick = { onSelectTab(MainTab.LEDGER) },
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    val addInteraction = remember { MutableInteractionSource() }
                    val haloColor = extended.brandPrimary.copy(alpha = 0.24f)
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(haloColor, Color.Transparent),
                                        radius = size.minDimension * 0.56f,
                                    ),
                                    radius = size.minDimension * 0.56f,
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .pressScale(addInteraction, pressedScale = 0.90f)
                                .shadow(
                                    elevation = 6.dp,
                                    shape = CircleShape,
                                    ambientColor = extended.brandPrimary,
                                    spotColor = extended.brandPrimary,
                                )
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            extended.brandGradientStart,
                                            extended.brandGradientEnd,
                                        ),
                                    ),
                                )
                                .clickable(
                                    interactionSource = addInteraction,
                                    indication = null,
                                    onClick = onAddRecord,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "记一笔",
                                modifier = Modifier.size(25.dp),
                                tint = Color.White,
                            )
                        }
                    }
                }
                DockTabItem(
                    tab = MainTab.PENDING,
                    icon = Icons.Rounded.Inbox,
                    selected = selectedTab == MainTab.PENDING,
                    badgeCount = pendingCount,
                    onClick = { onSelectTab(MainTab.PENDING) },
                    modifier = Modifier.weight(1f),
                )
                DockTabItem(
                    tab = MainTab.STATISTICS,
                    icon = Icons.Rounded.PieChart,
                    selected = selectedTab == MainTab.STATISTICS,
                    badgeCount = 0,
                    onClick = { onSelectTab(MainTab.STATISTICS) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DockTabItem(
    tab: MainTab,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = yanHuoColors
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            extended.brandPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "dockTabColor",
    )
    val pillBackground by animateColorAsState(
        targetValue = if (selected) {
            extended.brandContainer
        } else {
            Color.Transparent
        },
        label = "dockTabPill",
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(pillBackground)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = icon,
                    contentDescription = tab.label,
                    modifier = Modifier.size(22.dp),
                    tint = contentColor,
                )
                if (badgeCount > 0) {
                    Surface(
                        modifier = Modifier.offset(x = 8.dp, y = (-4).dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                    ) {
                        Text(
                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp),
                            color = Color.White,
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Text(
                text = tab.label,
                color = contentColor,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}
