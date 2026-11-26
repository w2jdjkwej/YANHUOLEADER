package com.yanhuozhang.offline

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.yanhuozhang.offline.system.MonthlyAnalysisScheduler
import com.yanhuozhang.offline.system.ReminderScheduler
import com.yanhuozhang.offline.system.shouldLockApp
import com.yanhuozhang.offline.ui.GradientHeroPanel
import com.yanhuozhang.offline.ui.YanHuoApp
import com.yanhuozhang.offline.ui.theme.YanHuoTheme
import com.yanhuozhang.offline.ui.theme.yanHuoColors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private var locked by mutableStateOf(true)
    private var lastStoppedAtMillis = 0L
    private var promptVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            YanHuoTheme {
                if (locked) {
                    LockedScreen(onUnlock = ::showAuthenticationPrompt)
                } else {
                    YanHuoApp()
                }
            }
        }

        lifecycleScope.launch {
            val settings = (application as YanHuoApplication).container.settingsRepository.settings.first()
            ReminderScheduler.schedule(this@MainActivity, settings.reminderEnabled, settings.reminderHour, settings.reminderMinute)
            MonthlyAnalysisScheduler.scheduleNext(this@MainActivity)
        }
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch {
            val settings = (application as YanHuoApplication).container.settingsRepository.settings.first()
            locked = shouldLockApp(
                settings = settings,
                lastStoppedAtMillis = lastStoppedAtMillis,
                nowMillis = SystemClock.elapsedRealtime(),
            )
            if (locked) {
                showAuthenticationPrompt()
            }
        }
    }

    override fun onStop() {
        lastStoppedAtMillis = SystemClock.elapsedRealtime()
        super.onStop()
    }

    private fun showAuthenticationPrompt() {
        if (promptVisible) {
            return
        }
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val canAuthenticate = BiometricManager.from(this).canAuthenticate(authenticators)
        if (canAuthenticate != BiometricManager.BIOMETRIC_SUCCESS) {
            locked = false
            return
        }

        promptVisible = true
        val prompt = BiometricPrompt(
            this,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    promptVisible = false
                    locked = false
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    promptVisible = false
                }
            },
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("解锁烟火账")
            .setSubtitle("使用指纹、人脸或设备锁屏凭据")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(promptInfo)
    }
}

@androidx.compose.runtime.Composable
private fun LockedScreen(onUnlock: () -> Unit) {
    val extended = yanHuoColors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        GradientHeroPanel(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.size(64.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = extended.onObsidianGlass,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = extended.onObsidian,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "烟火账已锁定",
                    color = extended.onObsidian,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "验证指纹、人脸或设备密码后继续",
                    color = extended.onObsidianMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onUnlock,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = extended.obsidianStart,
                    ),
                ) {
                    Text("立即解锁", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
