package com.yanhuozhang.offline.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.yanhuozhang.offline.core.AnalyticsCalculator
import com.yanhuozhang.offline.core.CategoryExpense
import com.yanhuozhang.offline.core.DashboardSummary
import com.yanhuozhang.offline.core.LedgerTime
import com.yanhuozhang.offline.core.MonthlyTrendPoint
import com.yanhuozhang.offline.data.CategoryEntity
import com.yanhuozhang.offline.data.LedgerInput
import com.yanhuozhang.offline.data.LedgerRecordEntity
import com.yanhuozhang.offline.data.PersonalRuleInput
import com.yanhuozhang.offline.data.TransactionEventEntity
import com.yanhuozhang.offline.data.isUncategorized
import com.yanhuozhang.offline.settings.AppSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val records: List<LedgerRecordEntity> = emptyList(),
    val pendingEvents: List<TransactionEventEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val dashboard: DashboardSummary = DashboardSummary(0, 0, 0, 0),
    val trend: List<MonthlyTrendPoint> = emptyList(),
    val categoryRanking: List<CategoryExpense> = emptyList(),
    val unclassifiedCount: Int = 0,
)

/** 主界面四个标签页（首页、账单、待确认、统计）的数据和操作。 */
class MainViewModel(application: Application) : YanHuoViewModel(application) {
    private val repository = container.ledgerRepository
    private val settingsRepository = container.settingsRepository
    private val notificationManager = container.notificationManager

    val uiState: StateFlow<MainUiState> = combine(
        repository.records,
        repository.pendingEvents,
        repository.categories,
        settingsRepository.settings,
    ) { records, pending, categories, settings ->
        val now = LedgerTime.now()
        val uncategorizedId = categories.firstOrNull { category -> category.isUncategorized }?.id
        MainUiState(
            records = records,
            pendingEvents = pending,
            categories = categories,
            settings = settings,
            dashboard = AnalyticsCalculator.dashboard(records, pending.size, now),
            trend = AnalyticsCalculator.sixMonthTrend(records, now),
            categoryRanking = AnalyticsCalculator.categoryRanking(records, now),
            unclassifiedCount = if (uncategorizedId == null) {
                0
            } else {
                records.count { record -> record.categoryId == uncategorizedId }
            },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
    )

    fun deleteRecord(recordId: Long) {
        launchOperation("账单已移入已删除") {
            repository.softDelete(recordId, System.currentTimeMillis())
        }
    }

    fun confirmPending(eventId: Long, input: LedgerInput, rule: PersonalRuleInput?) {
        launchOperation("待确认账单已处理") {
            repository.confirmPendingAsNewRecord(eventId, input, System.currentTimeMillis())
            if (rule != null) {
                repository.saveRule(rule, System.currentTimeMillis())
            }
            notificationManager.cancelPending(eventId)
        }
    }

    fun mergePending(eventId: Long, recordId: Long) {
        launchOperation("观察事件已合并") {
            repository.mergePending(eventId, recordId)
            notificationManager.cancelPending(eventId)
        }
    }

    fun ignorePending(eventId: Long) {
        launchOperation("该事件已忽略") {
            repository.ignorePending(eventId, System.currentTimeMillis())
            notificationManager.cancelPending(eventId)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(true)
        }
    }
}
