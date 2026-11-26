package com.yanhuozhang.offline.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yanhuozhang.offline.AppContainer
import com.yanhuozhang.offline.YanHuoApplication
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * 各页面 ViewModel 的共同部分：取依赖容器、发一次性提示、执行带成功/失败提示的操作。
 *
 * 提示走 Channel 而不是 SharedFlow：界面暂时不在（比如应用锁盖住了）时先排队，回来再弹，
 * 发送方也不会因为没人收而挂起。界面层只有 YanHuoApp 一个收集者，显示到当前页面的 SnackbarHost。
 */
abstract class YanHuoViewModel(application: Application) : AndroidViewModel(application) {
    protected val container: AppContainer = (application as YanHuoApplication).container

    private val messageChannel = Channel<String>(Channel.UNLIMITED)

    val messages: Flow<String> = messageChannel.receiveAsFlow()

    protected fun showMessage(message: String) {
        messageChannel.trySend(message)
    }

    /** 执行一个会改数据的操作：成功时提示 [successMessage]，失败时提示异常信息。 */
    protected fun launchOperation(successMessage: String, operation: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                operation()
                showMessage(successMessage)
            } catch (error: Exception) {
                showMessage(error.message ?: "操作失败")
            }
        }
    }
}
