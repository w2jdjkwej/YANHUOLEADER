package com.yanhuozhang.offline.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.yanhuozhang.offline.data.LedgerInput
import com.yanhuozhang.offline.data.PersonalRuleInput
import com.yanhuozhang.offline.recognition.ScreenshotRecognitionResult
import com.yanhuozhang.offline.recognition.ScreenshotRecognitionState
import com.yanhuozhang.offline.recognition.readScreenshotBytes
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * “记录一笔 / 编辑账单”表单：保存账单，以及从截图识别回填表单。
 *
 * 识别状态放在这里而不是表单里：应用锁会让界面重建，识别结果要能等界面回来再交给新表单。
 */
class RecordEditorViewModel(application: Application) : YanHuoViewModel(application) {
    private val repository = container.ledgerRepository
    private val screenshotRecognitionService = container.screenshotRecognitionService
    private val sharedScreenshotInbox = container.sharedScreenshotInbox
    private val screenshotRecognitionState =
        MutableStateFlow<ScreenshotRecognitionState>(ScreenshotRecognitionState.Idle)
    private var screenshotRecognitionJob: Job? = null
    private var nextScreenshotRequestId = 0L

    val screenshotRecognition: StateFlow<ScreenshotRecognitionState> =
        screenshotRecognitionState.asStateFlow()

    /** 系统分享过来、等待识别的截图。 */
    val pendingSharedScreenshot: StateFlow<File?> = sharedScreenshotInbox.pendingScreenshot

    fun addRecord(input: LedgerInput, rule: PersonalRuleInput? = null) {
        launchOperation("账单已保存") {
            repository.addManual(input, System.currentTimeMillis(), rule)
        }
    }

    fun updateRecord(recordId: Long, input: LedgerInput, rule: PersonalRuleInput? = null) {
        launchOperation("账单已更新") {
            repository.updateRecord(recordId, input, System.currentTimeMillis(), rule)
            container.notificationManager.cancelClassificationRequired(recordId)
        }
    }

    fun recognizeScreenshot(uri: Uri) {
        startScreenshotRecognition {
            val input = getApplication<Application>().contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("无法读取这张图片")
            input.use(::readScreenshotBytes)
        }
    }

    fun recognizeSharedScreenshot(file: File) {
        if (!sharedScreenshotInbox.take(file)) return
        startScreenshotRecognition {
            try {
                file.readBytes()
            } finally {
                file.delete()
            }
        }
    }

    fun cancelScreenshotRecognition() {
        screenshotRecognitionJob?.cancel()
        screenshotRecognitionJob = null
        screenshotRecognitionState.value = ScreenshotRecognitionState.Idle
    }

    /** 表单已经用识别结果回填后调用，回到空闲状态。 */
    fun consumeScreenshotRecognition(requestId: Long) {
        val state = screenshotRecognitionState.value
        if (state is ScreenshotRecognitionState.Finished && state.requestId == requestId) {
            screenshotRecognitionState.value = ScreenshotRecognitionState.Idle
        }
    }

    private fun startScreenshotRecognition(loadImage: () -> ByteArray) {
        screenshotRecognitionJob?.cancel()
        val requestId = ++nextScreenshotRequestId
        screenshotRecognitionState.value = ScreenshotRecognitionState.Running(requestId)
        screenshotRecognitionJob = viewModelScope.launch {
            val result = try {
                val bytes = withContext(Dispatchers.IO) { loadImage() }
                screenshotRecognitionService.recognize(bytes)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                ScreenshotRecognitionResult.Failed(error.message ?: "截图识别失败")
            }
            val current = screenshotRecognitionState.value
            if (current is ScreenshotRecognitionState.Running && current.requestId == requestId) {
                screenshotRecognitionState.value = ScreenshotRecognitionState.Finished(requestId, result)
            }
        }
    }
}
