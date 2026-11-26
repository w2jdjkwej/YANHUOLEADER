package com.yanhuozhang.offline.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yanhuozhang.offline.core.AccountingRules
import com.yanhuozhang.offline.core.AccountingType
import com.yanhuozhang.offline.core.LedgerTime
import com.yanhuozhang.offline.core.MoneyParser
import com.yanhuozhang.offline.core.PaymentChannel
import com.yanhuozhang.offline.core.StatisticsEffect
import com.yanhuozhang.offline.core.TransactionDirection
import com.yanhuozhang.offline.data.CategoryEntity
import com.yanhuozhang.offline.data.LedgerInput
import com.yanhuozhang.offline.data.LedgerRecordEntity
import com.yanhuozhang.offline.data.PersonalRuleInput
import com.yanhuozhang.offline.data.TransactionEventEntity
import com.yanhuozhang.offline.data.isUncategorized
import com.yanhuozhang.offline.recognition.PossibleDuplicateFinder
import com.yanhuozhang.offline.recognition.ScreenshotRecognitionResult
import com.yanhuozhang.offline.recognition.ScreenshotRecognitionState
import com.yanhuozhang.offline.ui.theme.moneyColors
import com.yanhuozhang.offline.ui.theme.yanHuoColors
import kotlinx.coroutines.delay
import java.math.BigDecimal
import java.time.Instant
import java.time.format.DateTimeFormatter

private enum class MetaDrawerSection {
    NONE,
    CHANNEL,
    NOTE,
}

private val PrimaryAccountingTypes = listOf(
    AccountingType.EXPENSE,
    AccountingType.INCOME,
    AccountingType.TRANSFER,
)

private val SecondaryAccountingTypes = listOf(
    AccountingType.REFUND,
    AccountingType.FLOW,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordEditorDialog(
    existing: LedgerRecordEntity?,
    pendingEvent: TransactionEventEntity?,
    categories: List<CategoryEntity>,
    records: List<LedgerRecordEntity>,
    onDismiss: () -> Unit,
    onSave: (LedgerInput, PersonalRuleInput?) -> Unit,
    onDelete: (() -> Unit)? = null,
    screenshotRecognition: ScreenshotRecognitionState = ScreenshotRecognitionState.Idle,
    screenshotRecognitionAvailable: Boolean = false,
    onScreenshotPicked: ((Uri) -> Unit)? = null,
    onCancelScreenshotRecognition: () -> Unit = {},
    onScreenshotRecognitionConsumed: (Long) -> Unit = {},
    onOpenSettings: (() -> Unit)? = null,
) {
    val initialAmount = existing?.amountCents ?: pendingEvent?.amountCents
    var amountText by remember { mutableStateOf(initialAmount?.toYuanText().orEmpty()) }
    var accountingType by remember {
        mutableStateOf(existing?.accountingType ?: pendingEvent?.defaultAccountingType() ?: AccountingType.EXPENSE)
    }
    var direction by remember {
        mutableStateOf(existing?.direction ?: pendingEvent?.direction ?: TransactionDirection.OUT)
    }

    // 新增支出默认选中首个高频日常分类（如“餐饮”），而非“未分类”
    val initialCategoryId = remember(existing, pendingEvent, categories) {
        if (existing != null) {
            existing.categoryId
        } else if (pendingEvent != null) {
            null
        } else {
            val defaultType = AccountingRules.categoryType(AccountingType.EXPENSE)
            val sorted = CategoryVisuals.sortForPicker(
                categories.filter { it.accountingType == defaultType && it.isActive },
            )
            sorted.firstOrNull { !it.isUncategorized }?.id ?: sorted.firstOrNull()?.id
        }
    }
    var categoryId by remember { mutableStateOf(initialCategoryId) }

    var paymentChannel by remember {
        mutableStateOf(existing?.paymentChannel ?: pendingEvent?.defaultChannel() ?: PaymentChannel.CASH)
    }
    var counterparty by remember {
        mutableStateOf(existing?.counterparty ?: pendingEvent?.counterparty.orEmpty())
    }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var transactionTimeMillis by remember {
        mutableStateOf(
            existing?.transactionTimeMillis
                ?: pendingEvent?.transactionTimeMillis
                ?: System.currentTimeMillis(),
        )
    }
    var includeTransferInStats by remember {
        mutableStateOf(existing?.statisticsEffect != StatisticsEffect.NONE)
    }
    var adjustOriginalMonth by remember {
        mutableStateOf(
            existing?.accountingType == AccountingType.REFUND &&
                existing.statisticsTimeMillis != existing.transactionTimeMillis,
        )
    }
    var relatedRecordId by remember { mutableStateOf(existing?.relatedRecordId) }
    var saveRule by remember { mutableStateOf(true) }
    var updateHistoricalUncategorized by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var confirmDeleteOpen by remember { mutableStateOf(false) }

    // 折叠抽屉态：编辑态若已有商家或备注内容则自动展开回显
    var activeDrawer by remember {
        mutableStateOf(
            if ((existing != null || pendingEvent != null) &&
                (counterparty.isNotBlank() || note.isNotBlank())
            ) {
                MetaDrawerSection.NOTE
            } else {
                MetaDrawerSection.NONE
            },
        )
    }

    val showScreenshotEntry = onScreenshotPicked != null && existing == null && pendingEvent == null
    var screenshotNotice by remember { mutableStateOf<ScreenshotNotice?>(null) }
    var screenshotSetupHintOpen by remember { mutableStateOf(false) }
    var filledFromScreenshot by remember { mutableStateOf(false) }
    var screenshotAmountMissing by remember { mutableStateOf(false) }
    var screenshotTimeMissing by remember { mutableStateOf(false) }
    var counterpartyInferred by remember { mutableStateOf(false) }
    var counterpartyBasis by remember { mutableStateOf<String?>(null) }
    val screenshotPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            screenshotNotice = null
            screenshotSetupHintOpen = false
            onScreenshotPicked?.invoke(uri)
        }
    }

    LaunchedEffect(screenshotRecognition) {
        if (!showScreenshotEntry) return@LaunchedEffect
        val finished = screenshotRecognition as? ScreenshotRecognitionState.Finished
            ?: return@LaunchedEffect
        when (val result = finished.result) {
            is ScreenshotRecognitionResult.Recognized -> {
                val recognized = result.transaction
                accountingType = recognized.accountingType
                direction = recognized.direction
                categoryId = recognized.categoryId
                paymentChannel = recognized.paymentChannel
                recognized.amountCents?.let { cents -> amountText = cents.toYuanText() }
                recognized.counterparty?.let { text -> counterparty = text }
                recognized.note.takeIf { text -> text.isNotEmpty() }?.let { text -> note = text }
                recognized.transactionTimeMillis?.let { time -> transactionTimeMillis = time }
                includeTransferInStats = true
                adjustOriginalMonth = false
                relatedRecordId = null
                saveRule = !recognized.counterpartyInferred
                filledFromScreenshot = true
                screenshotAmountMissing = recognized.amountCents == null
                screenshotTimeMissing = recognized.transactionTimeMillis == null
                counterpartyInferred = recognized.counterpartyInferred
                counterpartyBasis = recognized.counterpartyBasis
                errorText = null
                screenshotNotice = ScreenshotNotice.Filled(recognized.warnings)
                if (!recognized.counterparty.isNullOrBlank() || recognized.note.isNotBlank()) {
                    activeDrawer = MetaDrawerSection.NOTE
                }
            }
            is ScreenshotRecognitionResult.Failed -> {
                screenshotNotice = ScreenshotNotice.Failed(result.reason)
            }
        }
        onScreenshotRecognitionConsumed(finished.requestId)
    }

    val categoryType = AccountingRules.categoryType(accountingType)
    val availableCategories = remember(categories, categoryType) {
        CategoryVisuals.sortForPicker(
            categories.filter { category ->
                category.accountingType == categoryType && category.isActive
            },
        )
    }
    val selectedCategory = categories.firstOrNull { category -> category.id == categoryId }
    val selectedRelatedRecord = records.firstOrNull { record -> record.id == relatedRecordId }
    val canSavePersonalRule =
        accountingType == AccountingType.EXPENSE &&
            counterparty.isNotBlank() &&
            selectedCategory != null &&
            !selectedCategory.isUncategorized
    val duplicateAmountCents = if (filledFromScreenshot) MoneyParser.parseUserInputCents(amountText) else null
    val possibleDuplicates = remember(
        records,
        duplicateAmountCents,
        direction,
        transactionTimeMillis,
        screenshotTimeMissing,
    ) {
        if (duplicateAmountCents == null) {
            emptyList()
        } else {
            PossibleDuplicateFinder.find(
                records = records,
                amountCents = duplicateAmountCents,
                direction = direction,
                transactionTimeMillis = transactionTimeMillis,
                windowMillis = if (screenshotTimeMissing) {
                    PossibleDuplicateFinder.UNKNOWN_TIME_WINDOW_MILLIS
                } else {
                    PossibleDuplicateFinder.KNOWN_TIME_WINDOW_MILLIS
                },
            )
        }
    }

    val amountAccent = when (accountingType) {
        AccountingType.INCOME -> moneyColors.income
        AccountingType.EXPENSE -> moneyColors.expense
        else -> MaterialTheme.colorScheme.onSurface
    }
    val runningRequestId = (screenshotRecognition as? ScreenshotRecognitionState.Running)?.requestId
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = yanHuoColors
    val context = LocalContext.current

    fun switchAccountingType(candidate: AccountingType) {
        accountingType = candidate
        direction = if (candidate == AccountingType.INCOME) {
            TransactionDirection.IN
        } else {
            TransactionDirection.OUT
        }
        val nextCategoryType = AccountingRules.categoryType(candidate)
        val sortedNext = CategoryVisuals.sortForPicker(
            categories.filter { it.accountingType == nextCategoryType && it.isActive },
        )
        categoryId = if (existing == null && pendingEvent == null) {
            sortedNext.firstOrNull { !it.isUncategorized }?.id ?: sortedNext.firstOrNull()?.id
        } else {
            null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // 顶部拖拽条
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
            }

            // 精简顶栏：左侧分层类型切换（支出 | 收入 | 转账 + 更多▾），右侧删除（编辑态）与关闭
            EditorHeaderTypeBar(
                selectedType = accountingType,
                onSelectType = ::switchAccountingType,
                onDelete = onDelete?.let { { confirmDeleteOpen = true } },
                onDismiss = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = YanHuoDimens.ScreenPadding)
                    .padding(bottom = 10.dp),
            )

            // 主表单内容区（高度紧凑，首屏即可完整呈现，展开抽屉或输入法时平滑滚动）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = YanHuoDimens.ScreenPadding)
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 紧凑金额输入卡 + 内联 AI 截图识别胶囊
                YanHuoPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "¥",
                                    color = amountAccent.copy(alpha = 0.72f),
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    modifier = Modifier.padding(bottom = 3.dp),
                                )
                                BasicTextField(
                                    value = amountText,
                                    onValueChange = { value ->
                                        amountText = value
                                        errorText = null
                                        screenshotAmountMissing = false
                                    },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.displaySmall.copy(
                                        fontSize = 32.sp,
                                        lineHeight = 36.sp,
                                        color = amountAccent,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    cursorBrush = SolidColor(extended.brandPrimary),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                    decorationBox = { innerTextField ->
                                        if (amountText.isEmpty()) {
                                            Text(
                                                text = "0.00",
                                                style = MaterialTheme.typography.displaySmall.copy(
                                                    fontSize = 32.sp,
                                                    lineHeight = 36.sp,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                color = extended.textMuted.copy(alpha = 0.55f),
                                            )
                                        }
                                        innerTextField()
                                    },
                                )
                            }

                            if (showScreenshotEntry) {
                                InlineScreenshotPill(
                                    running = runningRequestId != null,
                                    onClick = {
                                        if (runningRequestId != null) {
                                            onCancelScreenshotRecognition()
                                        } else if (screenshotRecognitionAvailable) {
                                            screenshotSetupHintOpen = false
                                            screenshotPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            )
                                        } else {
                                            screenshotSetupHintOpen = !screenshotSetupHintOpen
                                        }
                                    },
                                )
                            }
                        }

                        if (screenshotAmountMissing) {
                            Text(
                                text = "截图里没有找到金额，请手动填写",
                                color = extended.warningAccent,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                // 仅在点击「截图识别」但未配置 DeepSeek 时轻量提示，平时零占位
                AnimatedVisibility(
                    visible = screenshotSetupHintOpen && !screenshotRecognitionAvailable && showScreenshotEntry,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = extended.brandContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "请先在设置中启用 DeepSeek 并填写 API Key",
                                modifier = Modifier.weight(1f),
                                color = extended.brandPrimary,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (onOpenSettings != null) {
                                TextButton(
                                    onClick = onOpenSettings,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text("去设置", color = extended.brandPrimary, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                // 识别进行中状态条（仅在识别运行时出现）
                if (showScreenshotEntry && runningRequestId != null) {
                    InlineScreenshotRunningBanner(
                        runningRequestId = runningRequestId,
                        onCancel = onCancelScreenshotRecognition,
                    )
                }

                screenshotNotice?.let { notice -> ScreenshotNoticePanel(notice) }

                // 转账 / 资金流转专属方向与统计选项
                if (accountingType == AccountingType.TRANSFER || accountingType == AccountingType.FLOW) {
                    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SegmentedCapsuleRow(
                                items = listOf(TransactionDirection.OUT, TransactionDirection.IN),
                                selected = direction,
                                labelOf = { dir -> if (dir == TransactionDirection.OUT) "转出" else "转入" },
                                onSelect = { dir -> direction = dir },
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { includeTransferInStats = !includeTransferInStats }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = includeTransferInStats,
                                    onCheckedChange = { includeTransferInStats = it },
                                )
                                Text("计入普通收入或支出统计", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // 退款原消费月份调整选项
                if (accountingType == AccountingType.REFUND) {
                    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { adjustOriginalMonth = !adjustOriginalMonth },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = adjustOriginalMonth,
                                    onCheckedChange = { adjustOriginalMonth = it },
                                )
                                Text("调整原消费月份（否则冲减退款当月）", style = MaterialTheme.typography.bodySmall)
                            }
                            if (adjustOriginalMonth) {
                                SelectionDropdown(
                                    label = "原消费账单",
                                    selectedText = selectedRelatedRecord?.let(::recordOptionText) ?: "请选择原消费账单",
                                    items = records.filter { record -> record.statisticsEffect == StatisticsEffect.ADD_EXPENSE },
                                    itemText = ::recordOptionText,
                                    onSelected = { record -> relatedRecordId = record.id },
                                )
                            }
                        }
                    }
                }

                // 5 列彩色语义分类网格（高频前置、未分类移至末尾、紧凑排布）
                YanHuoPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        CategoryGridPicker(
                            categories = availableCategories,
                            selectedId = categoryId,
                            onSelect = { id -> categoryId = id },
                        )
                    }
                }

                // 低频字段折叠抽屉胶囊条：[支付方式 ▾] [交易时间 ▾] [商家/备注 +]
                val compactTimeLabel = remember(transactionTimeMillis) {
                    val zone = LedgerTime.zone
                    val zdt = Instant.ofEpochMilli(transactionTimeMillis).atZone(zone)
                    val today = LedgerTime.today()
                    when (zdt.toLocalDate()) {
                        today -> "今天 ${compactTimeFormatter.format(zdt)}"
                        today.minusDays(1) -> "昨天 ${compactTimeFormatter.format(zdt)}"
                        else -> compactDateTimeFormatter.format(zdt)
                    }
                }
                val noteChipLabel = remember(counterparty, note) {
                    val parts = listOf(counterparty.trim(), note.trim()).filter { it.isNotEmpty() }
                    if (parts.isEmpty()) "商家/备注 +" else parts.joinToString(" · ")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickMetaChip(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        label = "${paymentChannelLabel(paymentChannel)} ▾",
                        active = activeDrawer == MetaDrawerSection.CHANNEL,
                        onClick = {
                            activeDrawer = if (activeDrawer == MetaDrawerSection.CHANNEL) {
                                MetaDrawerSection.NONE
                            } else {
                                MetaDrawerSection.CHANNEL
                            }
                        },
                    )
                    QuickMetaChip(
                        icon = Icons.Rounded.Schedule,
                        label = "$compactTimeLabel ▾",
                        active = screenshotTimeMissing,
                        warning = screenshotTimeMissing,
                        onClick = {
                            openDateTimePicker(
                                context = context,
                                timeMillis = transactionTimeMillis,
                                onTimeChanged = { time ->
                                    transactionTimeMillis = time
                                    screenshotTimeMissing = false
                                },
                            )
                        },
                    )
                    QuickMetaChip(
                        icon = Icons.Rounded.EditNote,
                        label = noteChipLabel,
                        active = activeDrawer == MetaDrawerSection.NOTE || counterparty.isNotBlank() || note.isNotBlank(),
                        onClick = {
                            activeDrawer = if (activeDrawer == MetaDrawerSection.NOTE) {
                                MetaDrawerSection.NONE
                            } else {
                                MetaDrawerSection.NOTE
                            }
                        },
                    )
                }

                if (screenshotTimeMissing) {
                    Text(
                        text = "截图里没有可用的交易时间，已使用当前时间，请点上方时间核对",
                        modifier = Modifier.padding(horizontal = 4.dp),
                        color = extended.warningAccent,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                // 抽屉内容：支付方式选择
                AnimatedVisibility(
                    visible = activeDrawer == MetaDrawerSection.CHANNEL,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "支付方式",
                                color = extended.textSecondary,
                                style = MaterialTheme.typography.labelMedium,
                            )
                            SegmentedCapsuleRow(
                                items = PaymentChannel.entries,
                                selected = paymentChannel,
                                labelOf = ::paymentChannelLabel,
                                onSelect = { channel ->
                                    paymentChannel = channel
                                    activeDrawer = MetaDrawerSection.NONE
                                },
                            )
                        }
                    }
                }

                // 抽屉内容：商家 / 交易对象 & 备注
                AnimatedVisibility(
                    visible = activeDrawer == MetaDrawerSection.NOTE,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SoftFilledField(
                                value = counterparty,
                                onValueChange = { text ->
                                    counterparty = text
                                    counterpartyInferred = false
                                },
                                label = if (counterpartyInferred) "交易对象（推测）" else "商家 / 交易对象（可选）",
                                supportingText = if (counterpartyInferred) {
                                    "截图上没有写明，${counterpartyBasis ?: "由截图内容推测"}"
                                } else {
                                    null
                                },
                            )
                            SoftFilledField(
                                value = note,
                                onValueChange = { note = it },
                                label = "备注（可选）",
                            )
                        }
                    }
                }

                // 个人自动分类规则（当商家非空且分类有效时显示）
                if (canSavePersonalRule) {
                    YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { saveRule = !saveRule },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = saveRule, onCheckedChange = { saveRule = it })
                                Text(
                                    text = "记住此对象，以后自动归为「${selectedCategory?.name.orEmpty()}」",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            if (saveRule) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { updateHistoricalUncategorized = !updateHistoricalUncategorized },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = updateHistoricalUncategorized,
                                        onCheckedChange = { updateHistoricalUncategorized = it },
                                    )
                                    Text("同时整理历史相同对象的未分类账单", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                if (possibleDuplicates.isNotEmpty()) {
                    PossibleDuplicatePanel(possibleDuplicates)
                }

                errorText?.let { message ->
                    Text(
                        text = message,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            // 底部固定常驻保存栏（首屏免滚动一键保存）
            HorizontalDivider(thickness = 0.5.dp, color = extended.cardBorder)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = YanHuoDimens.ScreenPadding, vertical = 10.dp),
            ) {
                Button(
                    onClick = {
                        val amountCents = MoneyParser.parseUserInputCents(amountText)
                        if (amountCents == null) {
                            errorText = "请输入大于 0 且最多两位小数的金额"
                            return@Button
                        }
                        if (adjustOriginalMonth && selectedRelatedRecord == null) {
                            errorText = "请选择原消费账单"
                            return@Button
                        }
                        val effect = AccountingRules.statisticsEffect(accountingType, direction, includeTransferInStats)
                        val statisticsTime = if (accountingType == AccountingType.REFUND && adjustOriginalMonth) {
                            requireNotNull(selectedRelatedRecord).statisticsTimeMillis
                        } else {
                            transactionTimeMillis
                        }
                        val input = LedgerInput(
                            amountCents = amountCents,
                            direction = direction,
                            accountingType = accountingType,
                            statisticsEffect = effect,
                            categoryId = categoryId,
                            paymentChannel = paymentChannel,
                            counterparty = counterparty.ifBlank { null },
                            transactionTimeMillis = transactionTimeMillis,
                            statisticsTimeMillis = statisticsTime,
                            relatedRecordId = if (adjustOriginalMonth) relatedRecordId else null,
                            note = note,
                        )
                        val rule = if (saveRule && canSavePersonalRule) {
                            PersonalRuleInput(
                                matchText = counterparty,
                                direction = direction,
                                paymentChannel = null,
                                categoryId = categoryId,
                                accountingType = accountingType,
                                statisticsEffect = effect,
                                updateHistoricalUncategorized = updateHistoricalUncategorized,
                            )
                        } else {
                            null
                        }
                        onSave(input, rule)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.brandPrimary,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(
                        text = "保存账单",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    if (confirmDeleteOpen && onDelete != null) {
        YanHuoDialog(
            onDismissRequest = { confirmDeleteOpen = false },
            title = "删除这笔账单？",
            content = {
                Text(
                    text = "账单会移入「设置 → 已删除账单」，相关来源指纹将保留以防重复导入。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            actions = {
                TextButton(onClick = { confirmDeleteOpen = false }) { Text("取消") }
                Button(
                    onClick = {
                        confirmDeleteOpen = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("确认删除") }
            },
        )
    }
}

/**
 * 精简顶栏与分层类型切换：
 * 左侧高频分段控制器（支出 | 收入 | 转账）+ 低频类型下拉胶囊（更多 ▾ / 退款 ▾ / 资金流转 ▾），
 * 右侧放置删除按钮（编辑态浅红底）与关闭按钮 ✕。
 */
@Composable
private fun EditorHeaderTypeBar(
    selectedType: AccountingType,
    onSelectType: (AccountingType) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = yanHuoColors
    val isSecondarySelected = selectedType in SecondaryAccountingTypes
    var moreExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 高频分段控制器：支出 | 收入 | 转账
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (type in PrimaryAccountingTypes) {
                    val isSelected = selectedType == type
                    Surface(
                        onClick = { onSelectType(type) },
                        shape = RoundedCornerShape(9.dp),
                        color = if (isSelected) extended.bgSurface else Color.Transparent,
                        shadowElevation = if (isSelected) 1.dp else 0.dp,
                    ) {
                        Text(
                            text = accountingTypeLabel(type),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            color = if (isSelected) extended.brandPrimary else extended.textSecondary,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }

            // 低频类型下拉胶囊（退款 / 资金流转）
            Box {
                Surface(
                    onClick = { moreExpanded = true },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSecondarySelected) extended.brandContainer else extended.bgSurface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSecondarySelected) extended.brandPrimary.copy(alpha = 0.4f) else extended.cardBorder,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isSecondarySelected) accountingTypeLabel(selectedType) else "更多",
                            color = if (isSecondarySelected) extended.brandPrimary else extended.textSecondary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSecondarySelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "更多交易类型",
                            modifier = Modifier.size(15.dp),
                            tint = if (isSecondarySelected) extended.brandPrimary else extended.textSecondary,
                        )
                    }
                }
                DropdownMenu(
                    expanded = moreExpanded,
                    onDismissRequest = { moreExpanded = false },
                    containerColor = extended.bgSurface,
                ) {
                    for (type in SecondaryAccountingTypes) {
                        val selected = selectedType == type
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = accountingTypeLabel(type),
                                    color = if (selected) extended.brandPrimary else extended.textPrimary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                onSelectType(type)
                                moreExpanded = false
                            },
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onDelete != null) {
                Surface(
                    onClick = onDelete,
                    modifier = Modifier.size(34.dp),
                    shape = CircleShape,
                    color = extended.expenseSoft,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "删除账单",
                            modifier = Modifier.size(18.dp),
                            tint = moneyColors.expenseAccent,
                        )
                    }
                }
            }
            Surface(
                onClick = onDismiss,
                modifier = Modifier.size(34.dp),
                shape = CircleShape,
                color = extended.bgSurface,
                border = BorderStroke(1.dp, extended.cardBorder),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭",
                        modifier = Modifier.size(18.dp),
                        tint = extended.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineScreenshotPill(
    running: Boolean,
    onClick: () -> Unit,
) {
    val extended = yanHuoColors
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = extended.brandContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (running) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = extended.brandPrimary,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = extended.brandPrimary,
                )
            }
            Text(
                text = if (running) "识别中" else "截图识别",
                color = extended.brandPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun InlineScreenshotRunningBanner(
    runningRequestId: Long,
    onCancel: () -> Unit,
) {
    var elapsedSeconds by remember(runningRequestId) { mutableIntStateOf(0) }
    LaunchedEffect(runningRequestId) {
        while (true) {
            delay(1_000)
            elapsedSeconds += 1
        }
    }
    val extended = yanHuoColors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = extended.brandContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = extended.brandPrimary,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "正在识别截图…",
                    color = extended.textPrimary,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = "思考模式可能需要几十秒 · 已用 $elapsedSeconds 秒",
                    color = extended.textSecondary,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            TextButton(onClick = onCancel) {
                Text("取消", color = extended.brandPrimary)
            }
        }
    }
}

@Composable
private fun QuickMetaChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    warning: Boolean = false,
    onClick: () -> Unit,
) {
    val extended = yanHuoColors
    val bgColor = when {
        warning -> extended.warningSoft
        active -> extended.brandContainer
        else -> extended.bgSurface
    }
    val fgColor = when {
        warning -> extended.warningAccent
        active -> extended.brandPrimary
        else -> extended.textSecondary
    }
    val borderColor = when {
        warning -> extended.warningAccent.copy(alpha = 0.45f)
        active -> extended.brandPrimary.copy(alpha = 0.35f)
        else -> extended.cardBorder
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = fgColor,
            )
            Text(
                text = label,
                color = fgColor,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CategoryGridPicker(
    categories: List<CategoryEntity>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
) {
    val rows = categories.chunked(5)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (rowItems in rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (category in rowItems) {
                    val selected = category.id == selectedId
                    val visual = CategoryVisuals.of(category)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(category.id) }
                            .padding(vertical = 6.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        CategoryAvatar(
                            category = category,
                            size = 38.dp,
                            inverted = selected,
                        )
                        Text(
                            text = category.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            color = if (selected) {
                                visual.iconColor
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                repeat(5 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun <T> SelectionDropdown(
    label: String,
    selectedText: String,
    items: List<T>,
    itemText: (T) -> String,
    onSelected: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        Box {
            Surface(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                for (item in items) {
                    DropdownMenuItem(
                        text = { Text(itemText(item)) },
                        onClick = { onSelected(item); expanded = false },
                    )
                }
            }
        }
    }
}

private fun openDateTimePicker(
    context: android.content.Context,
    timeMillis: Long,
    onTimeChanged: (Long) -> Unit,
) {
    val zone = LedgerTime.zone
    val dateTime = Instant.ofEpochMilli(timeMillis).atZone(zone)
    DatePickerDialog(
        context,
        { _, year, month, day ->
            val selectedDate = dateTime.withYear(year).withMonth(month + 1).withDayOfMonth(day)
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    onTimeChanged(
                        selectedDate.withHour(hour).withMinute(minute).withSecond(0).toInstant().toEpochMilli(),
                    )
                },
                dateTime.hour,
                dateTime.minute,
                true,
            ).show()
        },
        dateTime.year,
        dateTime.monthValue - 1,
        dateTime.dayOfMonth,
    ).show()
}

private val compactTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val compactDateTimeFormatter = DateTimeFormatter.ofPattern("M/d HH:mm")

private fun Long.toYuanText(): String = BigDecimal(this).movePointLeft(2).stripTrailingZeros().toPlainString()

private fun TransactionEventEntity.defaultAccountingType(): AccountingType {
    return when (kind) {
        com.yanhuozhang.offline.core.ObservationKind.TRANSFER -> AccountingType.TRANSFER
        com.yanhuozhang.offline.core.ObservationKind.RED_PACKET -> AccountingType.TRANSFER
        com.yanhuozhang.offline.core.ObservationKind.REFUND -> AccountingType.REFUND
        com.yanhuozhang.offline.core.ObservationKind.PAYMENT -> AccountingType.EXPENSE
        com.yanhuozhang.offline.core.ObservationKind.UNKNOWN -> AccountingType.EXPENSE
    }
}

private fun TransactionEventEntity.defaultChannel(): PaymentChannel {
    return if (source == com.yanhuozhang.offline.core.EventSource.BANK_SMS) {
        PaymentChannel.BANK_CARD
    } else {
        PaymentChannel.WECHAT
    }
}

fun accountingTypeLabel(type: AccountingType): String = when (type) {
    AccountingType.INCOME -> "收入"
    AccountingType.EXPENSE -> "支出"
    AccountingType.TRANSFER -> "转账"
    AccountingType.FLOW -> "资金流转"
    AccountingType.REFUND -> "退款"
}

fun paymentChannelLabel(channel: PaymentChannel): String = when (channel) {
    PaymentChannel.WECHAT -> "微信"
    PaymentChannel.BANK_CARD -> "银行卡"
    PaymentChannel.CASH -> "现金"
    PaymentChannel.OTHER -> "其他"
}

private fun recordOptionText(record: LedgerRecordEntity): String {
    val label = record.counterparty?.takeIf { it.isNotBlank() } ?: record.note.ifBlank { "无备注" }
    return "¥${record.amountCents.toYuanText()} · $label"
}
