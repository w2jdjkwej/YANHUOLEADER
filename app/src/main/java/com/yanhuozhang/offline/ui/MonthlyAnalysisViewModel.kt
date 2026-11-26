package com.yanhuozhang.offline.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.yanhuozhang.offline.analysis.MonthlyAiAnalysis
import com.yanhuozhang.offline.analysis.MonthlyAnalysisGenerationResult
import com.yanhuozhang.offline.analysis.MonthlyAnalysisPayload
import com.yanhuozhang.offline.core.LedgerTime
import com.yanhuozhang.offline.core.affectsExpense
import com.yanhuozhang.offline.data.LedgerRecordEntity
import com.yanhuozhang.offline.data.LedgerStatus
import com.yanhuozhang.offline.data.MonthlyAnalysisReportEntity
import java.time.Instant
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 统计页上的月报卡片：最近一份月报和是否正在生成。 */
data class MonthlyAnalysisCardState(
    val latestReport: MonthlyAnalysisReportEntity? = null,
    val running: Boolean = false,
)

data class MonthlyAnalysisDetailState(
    val selectedMonth: YearMonth = LedgerTime.currentMonth(),
    val availableMonths: List<YearMonth> = emptyList(),
    val localAnalysis: MonthlyAnalysisPayload? = null,
    val aiAnalysis: MonthlyAiAnalysis? = null,
    val report: MonthlyAnalysisReportEntity? = null,
    val reportIsCurrent: Boolean = false,
    val deepSeekEnabled: Boolean = false,
    val running: Boolean = false,
)

/** 消费月报：统计页的月报卡片和独立的月度分析页共用，生成中的状态两边一致。 */
class MonthlyAnalysisViewModel(application: Application) : YanHuoViewModel(application) {
    private val repository = container.ledgerRepository
    private val settingsRepository = container.settingsRepository
    private val monthlyAnalysisRepository = container.monthlyAnalysisRepository
    private val running = MutableStateFlow(false)
    private val selectedMonth = MutableStateFlow(LedgerTime.currentMonth())

    val cardState: StateFlow<MonthlyAnalysisCardState> = combine(
        monthlyAnalysisRepository.latestReport,
        running,
    ) { report, isRunning ->
        MonthlyAnalysisCardState(report, isRunning)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MonthlyAnalysisCardState(),
    )

    /** (是否正在生成, DeepSeek 是否可用)。 */
    private val runtimeState = combine(running, settingsRepository.settings) { isRunning, settings ->
        isRunning to settings.deepSeekReady
    }

    val detailState: StateFlow<MonthlyAnalysisDetailState> = combine(
        repository.records,
        repository.categories,
        monthlyAnalysisRepository.reports,
        selectedMonth,
        runtimeState,
    ) { records, categories, reports, month, (isRunning, deepSeekReady) ->
        val snapshot = monthlyAnalysisRepository.createSnapshot(
            records = records,
            categories = categories,
            month = month,
        )
        val report = reports.firstOrNull { item -> item.monthKey == month.toString() }
        MonthlyAnalysisDetailState(
            selectedMonth = month,
            availableMonths = availableMonths(records, reports),
            localAnalysis = snapshot?.payload
                ?: monthlyAnalysisRepository.decodeLocalReport(report),
            aiAnalysis = monthlyAnalysisRepository.decodeAiReport(report),
            report = report,
            reportIsCurrent = snapshot != null && report?.inputFingerprint == snapshot.fingerprint,
            deepSeekEnabled = deepSeekReady,
            running = isRunning,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MonthlyAnalysisDetailState(),
    )

    fun selectMonth(month: YearMonth) {
        selectedMonth.value = month
    }

    fun analyzeCurrentMonth() {
        analyzeMonth(LedgerTime.currentMonth())
    }

    fun analyzeSelectedMonth() {
        analyzeMonth(selectedMonth.value)
    }

    private fun analyzeMonth(month: YearMonth) {
        if (running.value) return
        val monthLabel = "${month.year}年${month.monthValue}月"
        viewModelScope.launch {
            running.value = true
            try {
                when (
                    val result = monthlyAnalysisRepository.generate(
                        month = month,
                        force = true,
                    )
                ) {
                    is MonthlyAnalysisGenerationResult.Generated ->
                        showMessage("${monthLabel}账单分析已生成")
                    is MonthlyAnalysisGenerationResult.AlreadyCurrent ->
                        showMessage("${monthLabel}账单分析已是最新")
                    MonthlyAnalysisGenerationResult.DeepSeekUnavailable ->
                        showMessage("请先在设置中启用 DeepSeek 并填写 API Key")
                    MonthlyAnalysisGenerationResult.NoExpense ->
                        showMessage("${monthLabel}没有可分析的支出")
                    is MonthlyAnalysisGenerationResult.Failed ->
                        showMessage(result.reason)
                }
            } catch (error: Exception) {
                showMessage(error.message ?: "月度账单分析失败")
            } finally {
                running.value = false
            }
        }
    }

    /** 可选的月份：本月、有消费或退款的月份、已经生成过月报的月份，新的在前。 */
    private fun availableMonths(
        records: List<LedgerRecordEntity>,
        reports: List<MonthlyAnalysisReportEntity>,
    ): List<YearMonth> {
        return buildSet {
            add(LedgerTime.currentMonth())
            for (record in records) {
                if (record.status == LedgerStatus.ACTIVE && record.statisticsEffect.affectsExpense) {
                    add(
                        YearMonth.from(
                            Instant.ofEpochMilli(record.statisticsTimeMillis).atZone(LedgerTime.zone),
                        ),
                    )
                }
            }
            for (item in reports) {
                runCatching { YearMonth.parse(item.monthKey) }.getOrNull()?.let(::add)
            }
        }.sortedDescending()
    }
}
