package com.yanhuozhang.offline.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Rule
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yanhuozhang.offline.core.AccountingType
import com.yanhuozhang.offline.core.DefaultCategories
import com.yanhuozhang.offline.data.CategoryEntity
import com.yanhuozhang.offline.data.isUncategorized
import com.yanhuozhang.offline.settings.DeepSeekModel
import com.yanhuozhang.offline.settings.DeepSeekThinkingMode
import com.yanhuozhang.offline.settings.MerchantOcrSettings
import com.yanhuozhang.offline.system.PermissionHealthChecker
import com.yanhuozhang.offline.system.SystemSettingsIntents
import com.yanhuozhang.offline.ui.theme.yanHuoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private enum class PasswordAction {
    EXPORT,
    IMPORT,
}

private enum class SettingsSheet {
    DEEPSEEK,
    MERCHANT_OCR,
    REMINDER,
    CATEGORIES,
    RULES,
    DELETED,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var permissionHealth by rememberPermissionHealth()
    var activeSheet by remember { mutableStateOf<SettingsSheet?>(null) }
    var addingCategory by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var passwordAction by remember { mutableStateOf<PasswordAction?>(null) }
    var importBytes by remember { mutableStateOf<ByteArray?>(null) }

    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissionHealth = PermissionHealthChecker.check(context)
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissionHealth = PermissionHealthChecker.check(context)
    }
    var pendingExportPassword by remember { mutableStateOf<CharArray?>(null) }
    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val password = pendingExportPassword
        pendingExportPassword = null
        if (uri == null || password == null) {
            password?.fill('\u0000')
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { viewModel.createEncryptedBackup(password) }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream -> stream.write(bytes) }
                        ?: error("无法写入备份文件")
                }
                snackbarHostState.showSnackbar("加密备份已导出")
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(error.message ?: "备份失败")
            } finally {
                password.fill('\u0000')
            }
        }
    }
    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    importBytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream -> stream.readBytes() }
                            ?: error("无法读取备份文件")
                    }
                    passwordAction = PasswordAction.IMPORT
                } catch (error: Exception) {
                    snackbarHostState.showSnackbar(error.message ?: "读取失败")
                }
            }
        }
    }

    val notify: (String) -> Unit = { message ->
        scope.launch { snackbarHostState.showSnackbar(message) }
    }
    val openSettings: (Intent) -> Unit = { intent ->
        if (!SystemSettingsIntents.open(context, intent)) {
            notify("无法打开系统设置页，请手动前往系统设置完成授权")
        }
    }
    val requestPermission: (() -> Unit) -> Unit = { launch ->
        if (runCatching { launch() }.isFailure) {
            notify("无法弹出权限对话框，已跳转到应用权限页")
            openSettings(SystemSettingsIntents.appDetails(context))
        }
    }

    val settings = uiState.settings
    val allCorePermissionsReady = permissionHealth.notificationAccessGranted &&
        permissionHealth.paymentPageReaderReady &&
        permissionHealth.appNotificationsGranted &&
        permissionHealth.batteryOptimizationDisabled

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
                Column(modifier = Modifier.weight(1f)) {
                    Text("设置", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "权限、智能识别与本机数据",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                StatusPill(
                    text = if (allCorePermissionsReady) "权限正常" else "需检查权限",
                    positive = allCorePermissionsReady,
                )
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. 权限与后台运行
            item(key = "section-permissions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionLabel("权限与后台运行")
                    GroupedCard {
                        PermissionGroupRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = "微信通知访问",
                            granted = permissionHealth.notificationAccessGranted,
                            onClick = { openSettings(SystemSettingsIntents.notificationAccess()) },
                        )
                        HairlineDivider(startIndent = 60.dp)
                        SettingsRow(
                            title = "微信支付页面识别",
                            description = permissionHealth.paymentPageReaderDescription,
                            leading = { SettingsIconBadge(Icons.Rounded.AccessibilityNew, MaterialTheme.colorScheme.primary) },
                            trailing = {
                                StatusPill(
                                    text = if (permissionHealth.paymentPageReaderReady) "已连接" else "去设置",
                                    positive = permissionHealth.paymentPageReaderReady,
                                )
                            },
                            onClick = { openSettings(SystemSettingsIntents.accessibility()) },
                            inCard = false,
                        )
                        HairlineDivider(startIndent = 60.dp)
                        PermissionGroupRow(
                            icon = Icons.Rounded.Sms,
                            title = "接收新短信",
                            granted = permissionHealth.smsPermissionGranted,
                            onClick = { requestPermission { smsLauncher.launch(Manifest.permission.RECEIVE_SMS) } },
                        )
                        HairlineDivider(startIndent = 60.dp)
                        PermissionGroupRow(
                            icon = Icons.Rounded.Notifications,
                            title = "待确认通知",
                            granted = permissionHealth.appNotificationsGranted,
                            onClick = {
                                if (Build.VERSION.SDK_INT >= 33) {
                                    requestPermission { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                                } else {
                                    openSettings(SystemSettingsIntents.appNotifications(context))
                                }
                            },
                        )
                        HairlineDivider(startIndent = 60.dp)
                        PermissionGroupRow(
                            icon = Icons.Rounded.Security,
                            title = "HyperOS 自启动",
                            granted = null,
                            onClick = { openSettings(SystemSettingsIntents.xiaomiAutoStart(context)) },
                        )
                        HairlineDivider(startIndent = 60.dp)
                        PermissionGroupRow(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = "电池无限制",
                            granted = permissionHealth.batteryOptimizationDisabled,
                            onClick = { openSettings(SystemSettingsIntents.batteryOptimization()) },
                        )
                    }
                }
            }

            // 2. 自动记账与智能功能
            item(key = "section-smart") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionLabel("自动记账与智能功能")
                    GroupedCard {
                        val deepSeekSummary = if (settings.deepSeekReady) {
                            "${settings.deepSeekModel.displayName} · ${settings.deepSeekThinkingMode.displayName}"
                        } else if (settings.deepSeekApiKey.isBlank()) {
                            "未配置 API Key"
                        } else {
                            "已关闭"
                        }
                        SettingsRow(
                            title = "DeepSeek 分类与月报",
                            description = deepSeekSummary,
                            leading = { SettingsIconBadge(Icons.Rounded.AutoAwesome, MaterialTheme.colorScheme.primary) },
                            trailing = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatusPill(
                                        text = if (settings.deepSeekReady) "已启用" else "未启用",
                                        positive = settings.deepSeekReady,
                                    )
                                    Icon(
                                        Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = { activeSheet = SettingsSheet.DEEPSEEK },
                            inCard = false,
                        )
                        HairlineDivider(startIndent = 60.dp)
                        val ocr = settings.merchantOcr
                        val ocrSummary = buildString {
                            append(if (ocr.enabled) "裁剪 ${ocr.cropTopPercent}%–${ocr.cropBottomPercent}%" else "已关闭")
                            if (ocr.debugEnabled) append(" · 调试模式已开")
                        }
                        SettingsRow(
                            title = "微信商家截图识别",
                            description = ocrSummary,
                            leading = { SettingsIconBadge(Icons.Rounded.DocumentScanner, MaterialTheme.colorScheme.secondary) },
                            trailing = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatusPill(text = if (ocr.enabled) "开启" else "关闭", positive = ocr.enabled)
                                    Icon(
                                        Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = { activeSheet = SettingsSheet.MERCHANT_OCR },
                            inCard = false,
                        )
                        HairlineDivider(startIndent = 60.dp)
                        val reminderSummary = if (settings.reminderEnabled) {
                            "每天 %02d:%02d 汇总提醒".format(settings.reminderHour, settings.reminderMinute)
                        } else {
                            "已关闭"
                        }
                        SettingsRow(
                            title = "每日待确认提醒",
                            description = reminderSummary,
                            leading = { SettingsIconBadge(Icons.Rounded.Schedule, yanHuoColors.warningAccent) },
                            trailing = {
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            onClick = { activeSheet = SettingsSheet.REMINDER },
                            inCard = false,
                        )
                    }
                }
            }

            // 3. 账本管理
            item(key = "section-ledger") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionLabel("账本管理")
                    GroupedCard {
                        SettingsRow(
                            title = "分类管理",
                            description = "自定义名称、emoji、颜色与排序",
                            leading = { SettingsIconBadge(Icons.Rounded.Category, MaterialTheme.colorScheme.primary) },
                            trailing = { CountChevron("${uiState.categories.size} 个") },
                            onClick = { activeSheet = SettingsSheet.CATEGORIES },
                            inCard = false,
                        )
                        HairlineDivider(startIndent = 60.dp)
                        SettingsRow(
                            title = "个人归类规则",
                            description = "按商家名称自动匹配分类",
                            leading = { SettingsIconBadge(Icons.AutoMirrored.Rounded.Rule, MaterialTheme.colorScheme.secondary) },
                            trailing = { CountChevron("${uiState.rules.size} 条") },
                            onClick = { activeSheet = SettingsSheet.RULES },
                            inCard = false,
                        )
                        HairlineDivider(startIndent = 60.dp)
                        SettingsRow(
                            title = "已删除账单",
                            description = "误删账单可随时恢复",
                            leading = { SettingsIconBadge(Icons.Rounded.DeleteSweep, MaterialTheme.colorScheme.onSurfaceVariant) },
                            trailing = { CountChevron("${uiState.deletedRecords.size} 笔") },
                            onClick = { activeSheet = SettingsSheet.DELETED },
                            inCard = false,
                        )
                    }
                }
            }

            // 4. 安全与备份
            item(key = "section-security") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionLabel("安全与备份")
                    GroupedCard {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SettingsIconBadge(Icons.Rounded.Lock, MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("应用锁", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "使用指纹、人脸或设备锁屏密码",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Switch(
                                    checked = settings.appLockEnabled,
                                    onCheckedChange = { enabled ->
                                        viewModel.updateAppLock(enabled, settings.lockTimeoutSeconds)
                                    },
                                )
                            }
                            if (settings.appLockEnabled) {
                                SegmentedCapsuleRow(
                                    items = listOf(0, 60, 300),
                                    selected = settings.lockTimeoutSeconds,
                                    labelOf = { seconds -> if (seconds == 0) "离开立即锁" else "${seconds / 60} 分钟后" },
                                    onSelect = { seconds -> viewModel.updateAppLock(true, seconds) },
                                )
                            }
                        }
                        HairlineDivider(startIndent = 60.dp)
                        SettingsRow(
                            title = "导出加密备份",
                            description = "AES-256-GCM 密码加密，含账单与设置",
                            leading = { SettingsIconBadge(Icons.Rounded.CloudUpload, MaterialTheme.colorScheme.primary) },
                            trailing = {
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            onClick = { passwordAction = PasswordAction.EXPORT },
                            inCard = false,
                        )
                        HairlineDivider(startIndent = 60.dp)
                        SettingsRow(
                            title = "恢复备份",
                            description = "校验通过后事务性替换本机数据",
                            leading = { SettingsIconBadge(Icons.Rounded.CloudDownload, MaterialTheme.colorScheme.secondary) },
                            trailing = {
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            onClick = {
                                runCatching {
                                    openBackupLauncher.launch(arrayOf("application/octet-stream", "*/*"))
                                }.onFailure { notify("无法打开文件选择器") }
                            },
                            inCard = false,
                        )
                    }
                }
            }
        }
    }

    // 二级 BottomSheet 弹窗区
    when (activeSheet) {
        SettingsSheet.DEEPSEEK -> DeepSeekSettingsSheet(
            settings = settings,
            onDismiss = { activeSheet = null },
            onSave = { enabled, apiKey, model, thinkingMode ->
                viewModel.updateDeepSeek(enabled, apiKey, model, thinkingMode)
                activeSheet = null
            },
        )
        SettingsSheet.MERCHANT_OCR -> MerchantOcrSettingsSheet(
            settings = settings.merchantOcr,
            debugDirectory = viewModel.merchantOcrDebugDirectory,
            onDismiss = { activeSheet = null },
            onUpdate = viewModel::updateMerchantOcr,
            onClearDebug = viewModel::clearMerchantOcrDebugFiles,
            onError = notify,
        )
        SettingsSheet.REMINDER -> ReminderSettingsSheet(
            enabled = settings.reminderEnabled,
            hour = settings.reminderHour,
            minute = settings.reminderMinute,
            onDismiss = { activeSheet = null },
            onSave = { enabled, hour, minute ->
                viewModel.updateReminder(enabled, hour, minute)
                activeSheet = null
            },
            onError = notify,
        )
        SettingsSheet.CATEGORIES -> CategoriesManageSheet(
            categories = uiState.categories,
            onDismiss = { activeSheet = null },
            onAdd = { addingCategory = true },
            onEdit = { category -> editingCategory = category },
        )
        SettingsSheet.RULES -> RulesSheet(
            rules = uiState.rules,
            onDismiss = { activeSheet = null },
        )
        SettingsSheet.DELETED -> DeletedRecordsSheet(
            deletedRecords = uiState.deletedRecords,
            onDismiss = { activeSheet = null },
            onRestore = viewModel::restoreRecord,
        )
        null -> Unit
    }

    if (addingCategory) {
        CategoryDialog(
            title = "新增分类",
            initialName = "",
            initialType = AccountingType.EXPENSE,
            showType = true,
            initialOrder = uiState.categories.size,
            initialActive = true,
            initialColorHex = null,
            initialEmoji = null,
            onDismiss = { addingCategory = false },
            onSave = { name, type, order, _, colorHex, emoji ->
                viewModel.addCategory(name, type, order, colorHex, emoji)
                addingCategory = false
            },
        )
    }
    editingCategory?.let { category ->
        CategoryDialog(
            title = "编辑分类",
            initialName = category.name,
            initialType = category.accountingType,
            showType = false,
            initialOrder = category.sortOrder,
            initialActive = category.isActive,
            initialColorHex = category.colorHex,
            initialEmoji = category.emoji,
            nameEditable = !category.isUncategorized,
            onDismiss = { editingCategory = null },
            onSave = { name, _, order, active, colorHex, emoji ->
                viewModel.updateCategory(category, name, order, active, colorHex, emoji)
                editingCategory = null
            },
        )
    }
    passwordAction?.let { action ->
        PasswordDialog(
            title = if (action == PasswordAction.EXPORT) "设置备份密码" else "输入备份密码",
            onDismiss = { passwordAction = null; importBytes = null },
            onConfirm = { password ->
                passwordAction = null
                if (action == PasswordAction.EXPORT) {
                    pendingExportPassword = password
                    val fileName = "烟火账-${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))}.yhzbak"
                    runCatching { createBackupLauncher.launch(fileName) }.onFailure {
                        pendingExportPassword = null
                        password.fill('\u0000')
                        notify("无法打开文件保存对话框")
                    }
                } else {
                    val bytes = importBytes
                    importBytes = null
                    if (bytes != null) {
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { viewModel.restoreEncryptedBackup(bytes, password) }
                                notify("备份已恢复")
                            } catch (error: Exception) {
                                notify(error.message ?: "恢复失败")
                            } finally {
                                password.fill('\u0000')
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 6.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
private fun SettingsIconBadge(icon: ImageVector, tint: Color) {
    Surface(
        modifier = Modifier.size(34.dp),
        shape = RoundedCornerShape(10.dp),
        color = yanHuoColors.iconTileBg,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = yanHuoColors.iconTileFg,
            )
        }
    }
}

@Composable
private fun CountChevron(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PermissionGroupRow(
    icon: ImageVector,
    title: String,
    granted: Boolean?,
    onClick: () -> Unit,
) {
    SettingsRow(
        title = title,
        description = when (granted) {
            true -> "权限状态正常"
            false -> "点击前往系统设置开启"
            null -> "在小米安全中心检查状态"
        },
        leading = {
            SettingsIconBadge(
                icon = icon,
                tint = when (granted) {
                    true -> MaterialTheme.colorScheme.primary
                    false -> yanHuoColors.warningAccent
                    null -> MaterialTheme.colorScheme.secondary
                },
            )
        },
        trailing = {
            StatusPill(
                text = when (granted) {
                    true -> "已完成"
                    false -> "去设置"
                    null -> "检查"
                },
                positive = granted == true,
            )
        },
        onClick = onClick,
        inCard = false,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsBottomSheet(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.ime))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = YanHuoDimens.ScreenPadding)
                .padding(top = 10.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun DeepSeekSettingsSheet(
    settings: com.yanhuozhang.offline.settings.AppSettings,
    onDismiss: () -> Unit,
    onSave: (Boolean, String, DeepSeekModel, DeepSeekThinkingMode) -> Unit,
) {
    var enabled by remember(settings.deepSeekEnabled) { mutableStateOf(settings.deepSeekEnabled) }
    var apiKey by remember(settings.deepSeekApiKey) { mutableStateOf(settings.deepSeekApiKey) }
    var model by remember(settings.deepSeekModel) { mutableStateOf(settings.deepSeekModel) }
    var thinkingMode by remember(settings.deepSeekThinkingMode) { mutableStateOf(settings.deepSeekThinkingMode) }

    SettingsBottomSheet(
        title = "DeepSeek 分类与月报",
        subtitle = "用于本地规则无法判断的账单、消费月报及截图记账",
        onDismiss = onDismiss,
    ) {
        YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("启用 DeepSeek", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (apiKey.isBlank()) "需先填写下方 API Key" else "关闭后完全离线运行",
                            color = if (apiKey.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                SoftFilledField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = "DeepSeek API Key",
                    visualTransformation = PasswordVisualTransformation(),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("模型", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                    SegmentedCapsuleRow(
                        items = DeepSeekModel.entries,
                        selected = model,
                        labelOf = { it.displayName },
                        onSelect = { model = it },
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("响应模式", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                    SegmentedCapsuleRow(
                        items = DeepSeekThinkingMode.entries,
                        selected = thinkingMode,
                        labelOf = { it.displayName },
                        onSelect = { thinkingMode = it },
                    )
                }
                Text(
                    text = "思考模式更慢并消耗更多 Token。月报只发送消费与退款明细，不发送收入、转账、原始通知或短信。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
                Button(
                    onClick = { onSave(enabled, apiKey, model, thinkingMode) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("保存设置")
                }
            }
        }
    }
}

@Composable
private fun MerchantOcrSettingsSheet(
    settings: MerchantOcrSettings,
    debugDirectory: String,
    onDismiss: () -> Unit,
    onUpdate: (MerchantOcrSettings) -> Unit,
    onClearDebug: () -> Unit,
    onError: (String) -> Unit,
) {
    var cropTopText by remember(settings.cropTopPercent) { mutableStateOf(settings.cropTopPercent.toString()) }
    var cropBottomText by remember(settings.cropBottomPercent) { mutableStateOf(settings.cropBottomPercent.toString()) }

    SettingsBottomSheet(
        title = "微信商家截图识别",
        subtitle = "仅在收到微信支付通知且微信在前台时短暂截屏，纯本机识别不上传",
        onDismiss = onDismiss,
    ) {
        YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("支付通知到达时截屏识别商家", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "用本机 ML Kit OCR 校验金额并补全商家名",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = { enabled -> onUpdate(settings.copy(enabled = enabled)) },
                    )
                }
                HairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("调试模式", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "保存整屏与裁剪图及 OCR 日志，用于排查识别问题",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = settings.debugEnabled,
                        onCheckedChange = { debugEnabled -> onUpdate(settings.copy(debugEnabled = debugEnabled)) },
                    )
                }
                HairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                Text(
                    text = "识别裁剪区（占屏幕高度百分比，左右全宽，默认 5%–55%）",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SoftFilledField(
                        value = cropTopText,
                        onValueChange = { cropTopText = it },
                        label = "上边界 %",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    SoftFilledField(
                        value = cropBottomText,
                        onValueChange = { cropBottomText = it },
                        label = "下边界 %",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val top = cropTopText.toIntOrNull()
                            val bottom = cropBottomText.toIntOrNull()
                            if (top != null && bottom != null && MerchantOcrSettings.isValidCrop(top, bottom)) {
                                onUpdate(settings.copy(cropTopPercent = top, cropBottomPercent = bottom))
                            } else {
                                onError("请输入 0–100 的整数，且上边界小于下边界")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(52.dp),
                    ) { Text("保存") }
                }
                if (settings.debugEnabled) {
                    Text(
                        text = "调试目录：$debugDirectory",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                TextButton(onClick = onClearDebug) {
                    Text("清除所有调试截图与日志")
                }
            }
        }
    }
}

@Composable
private fun ReminderSettingsSheet(
    enabled: Boolean,
    hour: Int,
    minute: Int,
    onDismiss: () -> Unit,
    onSave: (Boolean, Int, Int) -> Unit,
    onError: (String) -> Unit,
) {
    var reminderEnabled by remember(enabled) { mutableStateOf(enabled) }
    var hourText by remember(hour) { mutableStateOf(hour.toString()) }
    var minuteText by remember(minute) { mutableStateOf(minute.toString()) }

    SettingsBottomSheet(
        title = "每日待确认汇总提醒",
        subtitle = "在固定时间提醒你处理未核对的交易事件",
        onDismiss = onDismiss,
    ) {
        YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("启用每日提醒", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftFilledField(
                        value = hourText,
                        onValueChange = { hourText = it },
                        label = "小时 (0-23)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    SoftFilledField(
                        value = minuteText,
                        onValueChange = { minuteText = it },
                        label = "分钟 (0-59)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                Button(
                    onClick = {
                        val h = hourText.toIntOrNull()
                        val m = minuteText.toIntOrNull()
                        if (h != null && h in 0..23 && m != null && m in 0..59) {
                            onSave(reminderEnabled, h, m)
                        } else {
                            onError("请输入有效时间（0–23 时，0–59 分）")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("保存提醒")
                }
            }
        }
    }
}

@Composable
private fun CategoriesManageSheet(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (CategoryEntity) -> Unit,
) {
    SettingsBottomSheet(
        title = "分类管理",
        subtitle = "点按任意分类可修改图标、颜色、排序或停用",
        onDismiss = onDismiss,
    ) {
        Button(
            onClick = onAdd,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("新增分类")
        }
        GroupedCard {
            categories.forEachIndexed { index, category ->
                SettingsRow(
                    title = category.name,
                    description = accountingTypeLabel(category.accountingType),
                    leading = { CategoryAvatar(category = category, size = 38.dp) },
                    trailing = {
                        StatusPill(
                            text = if (category.isActive) "使用中" else "已停用",
                            positive = category.isActive,
                        )
                    },
                    onClick = { onEdit(category) },
                    inCard = false,
                )
                if (index != categories.lastIndex) {
                    HairlineDivider(startIndent = 64.dp)
                }
            }
        }
    }
}

@Composable
private fun RulesSheet(
    rules: List<com.yanhuozhang.offline.data.PersonalRuleEntity>,
    onDismiss: () -> Unit,
) {
    SettingsBottomSheet(
        title = "个人归类规则",
        subtitle = "在编辑账单并勾选「记住此对象」后会自动沉淀到这里",
        onDismiss = onDismiss,
    ) {
        if (rules.isEmpty()) {
            YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "还没有保存个人规则。",
                    modifier = Modifier.padding(20.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            GroupedCard {
                rules.forEachIndexed { index, rule ->
                    SettingsRow(
                        title = "「${rule.matchText}」",
                        description = "自动归为 ${accountingTypeLabel(rule.accountingType)}",
                        inCard = false,
                    )
                    if (index != rules.lastIndex) {
                        HairlineDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun DeletedRecordsSheet(
    deletedRecords: List<com.yanhuozhang.offline.data.LedgerRecordEntity>,
    onDismiss: () -> Unit,
    onRestore: (Long) -> Unit,
) {
    SettingsBottomSheet(
        title = "已删除账单",
        subtitle = "删除自动账单后会保留忽略指纹，恢复后重新计入统计",
        onDismiss = onDismiss,
    ) {
        if (deletedRecords.isEmpty()) {
            YanHuoPanel(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "没有已删除账单。",
                    modifier = Modifier.padding(20.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            GroupedCard {
                deletedRecords.forEachIndexed { index, record ->
                    val label = record.counterparty?.takeIf { it.isNotBlank() }
                        ?: record.note.ifBlank { "无备注" }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AmountText(cents = record.amountCents, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = { onRestore(record.id) }) {
                            Text("恢复")
                        }
                    }
                    if (index != deletedRecords.lastIndex) {
                        HairlineDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryDialog(
    title: String,
    initialName: String,
    initialType: AccountingType,
    showType: Boolean,
    initialOrder: Int,
    initialActive: Boolean,
    initialColorHex: String?,
    initialEmoji: String?,
    nameEditable: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (String, AccountingType, Int, Boolean, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var type by remember { mutableStateOf(initialType) }
    var orderText by remember { mutableStateOf(initialOrder.toString()) }
    var active by remember { mutableStateOf(initialActive) }
    var colorHex by remember {
        mutableStateOf(initialColorHex ?: DefaultCategories.fallbackPalette.first())
    }
    var emoji by remember {
        mutableStateOf(initialEmoji ?: DefaultCategories.FALLBACK_EMOJI)
    }
    val selectedColor = parseHexColorOrNull(colorHex) ?: MaterialTheme.colorScheme.primary

    YanHuoDialog(
        onDismissRequest = onDismiss,
        title = title,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        modifier = Modifier.size(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = selectedColor.pastelContainer(),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(emoji.ifBlank { DefaultCategories.FALLBACK_EMOJI }, fontSize = 23.sp)
                        }
                    }
                    SoftFilledField(
                        value = name,
                        onValueChange = { value -> name = value },
                        label = "分类名称",
                        supportingText = if (nameEditable) null else "系统分类不可改名",
                        enabled = nameEditable,
                        modifier = Modifier.weight(1f),
                    )
                }
                SoftFilledField(
                    value = emoji,
                    onValueChange = { value -> emoji = value.take(4) },
                    label = "图标 emoji",
                )
                Text("分类颜色", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (candidate in DefaultCategories.fallbackPalette) {
                        ColorSwatch(
                            hex = candidate,
                            selected = candidate.equals(colorHex, ignoreCase = true),
                            onClick = { colorHex = candidate },
                        )
                    }
                }
                if (showType) {
                    SegmentedCapsuleRow(
                        items = listOf(AccountingType.EXPENSE, AccountingType.INCOME, AccountingType.TRANSFER),
                        selected = type,
                        labelOf = ::accountingTypeLabel,
                        onSelect = { type = it },
                    )
                }
                SoftFilledField(
                    value = orderText,
                    onValueChange = { value -> orderText = value },
                    label = "排序值",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("启用此分类", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { value -> active = value })
                }
            }
        },
        actions = {
            TextButton(onClick = onDismiss) { Text("取消") }
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            name,
                            type,
                            orderText.toIntOrNull() ?: initialOrder,
                            active,
                            colorHex,
                            emoji.ifBlank { DefaultCategories.FALLBACK_EMOJI },
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
            ) { Text("保存") }
        },
    )
}

@Composable
private fun ColorSwatch(hex: String, selected: Boolean, onClick: () -> Unit) {
    val color = parseHexColorOrNull(hex) ?: MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        modifier = Modifier.size(34.dp),
        shape = CircleShape,
        color = color,
        border = if (selected) {
            BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface)
        } else {
            null
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun PasswordDialog(title: String, onDismiss: () -> Unit, onConfirm: (CharArray) -> Unit) {
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    YanHuoDialog(
        onDismissRequest = onDismiss,
        title = title,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SoftFilledField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = "至少 6 个字符",
                    visualTransformation = PasswordVisualTransformation(),
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        actions = {
            TextButton(onClick = onDismiss) { Text("取消") }
            Button(
                onClick = {
                    if (password.length < 6) error = "密码至少需要 6 个字符" else onConfirm(password.toCharArray())
                },
                shape = RoundedCornerShape(12.dp),
            ) { Text("确认") }
        },
    )
}
