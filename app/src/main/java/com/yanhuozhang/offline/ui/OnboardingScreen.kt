package com.yanhuozhang.offline.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanhuozhang.offline.system.PermissionHealthChecker
import com.yanhuozhang.offline.system.SystemSettingsIntents
import com.yanhuozhang.offline.ui.theme.yanHuoColors

@Composable
internal fun OnboardingScreen(onComplete: () -> Unit) {
    val context = LocalContext.current
    val extended = yanHuoColors
    var health by rememberPermissionHealth()
    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { health = PermissionHealthChecker.check(context) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { health = PermissionHealthChecker.check(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = YanHuoDimens.ScreenPadding, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GradientHeroPanel(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 26.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.size(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = extended.onObsidianGlass,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                            tint = extended.onObsidian,
                        )
                    }
                }
                Text(
                    text = "欢迎使用烟火账",
                    color = extended.onObsidian,
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "数据只保存在本机。开启下面权限后，微信支付即可自动入账并识别商家。",
                    color = extended.onObsidianMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        SectionHeader("开始前的准备", modifier = Modifier.padding(top = 4.dp))

        GroupedCard {
            OnboardingRow(
                title = "微信通知访问",
                description = "实时读取微信支付系统通知，自动记录金额与时间。",
                granted = health.notificationAccessGranted,
                onClick = { SystemSettingsIntents.open(context, SystemSettingsIntents.notificationAccess()) },
            )
            HairlineDivider()
            OnboardingRow(
                title = "微信支付页面识别",
                description = health.paymentPageReaderDescription,
                granted = health.paymentPageReaderReady,
                onClick = { SystemSettingsIntents.open(context, SystemSettingsIntents.accessibility()) },
            )
            HairlineDivider()
            OnboardingRow(
                title = "接收新短信",
                description = "仅处理新收到的微信支付与银行交易短信，不扫描历史短信。",
                granted = health.smsPermissionGranted,
                onClick = {
                    if (runCatching { smsPermissionLauncher.launch(Manifest.permission.RECEIVE_SMS) }.isFailure) {
                        SystemSettingsIntents.open(context, SystemSettingsIntents.appDetails(context))
                    }
                },
            )
            HairlineDivider()
            OnboardingRow(
                title = "待确认提醒",
                description = "仅在需要核对、手动分类或权限异常时提醒。",
                granted = health.appNotificationsGranted,
                onClick = {
                    val requested = Build.VERSION.SDK_INT >= 33 &&
                        runCatching {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }.isSuccess
                    if (!requested) {
                        SystemSettingsIntents.open(context, SystemSettingsIntents.appNotifications(context))
                    }
                },
            )
            HairlineDivider()
            OnboardingRow(
                title = "HyperOS 自启动",
                description = "在小米安全中心允许自启动，避免微信付款时进程被冻结。",
                granted = null,
                onClick = { SystemSettingsIntents.open(context, SystemSettingsIntents.xiaomiAutoStart(context)) },
            )
            HairlineDivider()
            OnboardingRow(
                title = "电池无限制",
                description = "将省电策略设为无限制，保证后台稳定运行。",
                granted = health.batteryOptimizationDisabled,
                onClick = { SystemSettingsIntents.open(context, SystemSettingsIntents.batteryOptimization()) },
            )
        }

        Spacer(Modifier.height(4.dp))
        Button(
            onClick = onComplete,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text("进入烟火账", style = MaterialTheme.typography.titleSmall)
        }
        Text(
            text = "未完成的权限可随时在设置页继续配置。",
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun OnboardingRow(
    title: String,
    description: String,
    granted: Boolean?,
    onClick: () -> Unit,
) {
    SettingsRow(
        title = title,
        description = description,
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
