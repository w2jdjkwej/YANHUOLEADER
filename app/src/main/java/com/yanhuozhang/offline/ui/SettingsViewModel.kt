package com.yanhuozhang.offline.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.yanhuozhang.offline.backup.BackupCodec
import com.yanhuozhang.offline.backup.BackupCrypto
import com.yanhuozhang.offline.core.AccountingType
import com.yanhuozhang.offline.data.CategoryEntity
import com.yanhuozhang.offline.data.LedgerRecordEntity
import com.yanhuozhang.offline.data.PersonalRuleEntity
import com.yanhuozhang.offline.settings.AppSettings
import com.yanhuozhang.offline.settings.DeepSeekModel
import com.yanhuozhang.offline.settings.DeepSeekThinkingMode
import com.yanhuozhang.offline.settings.MerchantOcrSettings
import com.yanhuozhang.offline.system.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val categories: List<CategoryEntity> = emptyList(),
    val rules: List<PersonalRuleEntity> = emptyList(),
    val deletedRecords: List<LedgerRecordEntity> = emptyList(),
)

/** 设置页：提醒、应用锁、DeepSeek、商家截图识别、分类与规则、备份恢复和已删除账单。 */
class SettingsViewModel(application: Application) : YanHuoViewModel(application) {
    private val repository = container.ledgerRepository
    private val settingsRepository = container.settingsRepository
    private val backupRepository = container.backupRepository
    private val merchantOcrDebugStore = container.merchantOcrDebugStore

    // 立即开始收集：打开设置页时开关已经是真实状态，不会从默认值动画切换过去。
    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        repository.categories,
        repository.rules,
        repository.deletedRecords,
    ) { settings, categories, rules, deletedRecords ->
        SettingsUiState(settings, categories, rules, deletedRecords)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SettingsUiState(),
    )

    val merchantOcrDebugDirectory: String
        get() = merchantOcrDebugStore.directory.absolutePath

    fun updateReminder(enabled: Boolean, hour: Int, minute: Int) {
        launchOperation("提醒设置已保存") {
            settingsRepository.setReminder(enabled, hour, minute)
            ReminderScheduler.schedule(getApplication<Application>(), enabled, hour, minute)
        }
    }

    fun updateAppLock(enabled: Boolean, timeoutSeconds: Int) {
        launchOperation("应用锁设置已保存") {
            settingsRepository.setAppLock(enabled, timeoutSeconds)
        }
    }

    fun updateDeepSeek(
        enabled: Boolean,
        apiKey: String,
        model: DeepSeekModel,
        thinkingMode: DeepSeekThinkingMode,
    ) {
        launchOperation("DeepSeek 设置已保存") {
            settingsRepository.setDeepSeek(enabled, apiKey, model, thinkingMode)
        }
    }

    fun updateMerchantOcr(settings: MerchantOcrSettings) {
        launchOperation("截图识别设置已保存") {
            settingsRepository.setMerchantOcr(settings)
        }
    }

    fun clearMerchantOcrDebugFiles() {
        viewModelScope.launch {
            val deletedCount = withContext(Dispatchers.IO) { merchantOcrDebugStore.clear() }
            showMessage("已清除 $deletedCount 个调试文件")
        }
    }

    fun addCategory(
        name: String,
        type: AccountingType,
        sortOrder: Int,
        colorHex: String? = null,
        emoji: String? = null,
    ) {
        launchOperation("分类已添加") {
            repository.addCategory(name, type, sortOrder, colorHex, emoji)
        }
    }

    fun updateCategory(
        category: CategoryEntity,
        name: String,
        sortOrder: Int,
        active: Boolean,
        colorHex: String? = null,
        emoji: String? = null,
    ) {
        launchOperation("分类已更新") {
            repository.updateCategory(category.id, name, sortOrder, active, colorHex, emoji)
        }
    }

    fun restoreRecord(recordId: Long) {
        launchOperation("账单已恢复") {
            repository.restore(recordId, System.currentTimeMillis())
        }
    }

    suspend fun createEncryptedBackup(password: CharArray): ByteArray {
        val settings = settingsRepository.settings.first()
        val envelope = backupRepository.exportEnvelope(
            createdAtMillis = System.currentTimeMillis(),
            settings = settings.toBackupSettings(),
        )
        return BackupCrypto.encrypt(BackupCodec.encode(envelope), password)
    }

    suspend fun restoreEncryptedBackup(bytes: ByteArray, password: CharArray) {
        val envelope = BackupCodec.decode(BackupCrypto.decrypt(bytes, password))
        backupRepository.restoreEnvelope(envelope)
        settingsRepository.restoreBackupSettings(envelope.settings)
    }
}
