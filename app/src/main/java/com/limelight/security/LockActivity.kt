package com.limelight.security

import android.os.Bundle
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.limelight.ui.theme.MoonlightTheme
import com.limelight.utils.UiHelper

/**
 * 应用锁锁屏 Activity。
 *
 * 必须继承 FragmentActivity，BiometricPrompt 需要其 FragmentManager。
 * 返回键不会 finish，只会把任务移到后台，避免绕过锁屏看到内容。
 */
class LockActivity : FragmentActivity() {
    private var biometricPrompt: BiometricPrompt? = null
    private var biometricPromptRequested = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiHelper.setLocale(this)

        if (!AppLockPrefs.isEnabled(this) || !AppLockController.isLocked()) {
            finish()
            return
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // 不允许通过返回键退出锁屏
                moveTaskToBack(true)
            }
        })

        val biometricAvailable =
            AppLockPrefs.isBiometricEnabled(this) && BiometricHelper.canAuthenticate(this)

        val view = ComposeView(this)
        view.setContent {
            MoonlightTheme {
                LockScreen(
                    biometricAvailable = biometricAvailable,
                    verifyPin = { pin -> AppLockPrefs.verifyPin(this, pin) },
                    onUnlocked = { unlockAndFinish() },
                    onBiometricClick = { showBiometricPrompt() },
                )
            }
        }
        setContentView(view)
    }

    override fun onResume() {
        super.onResume()

        if (!biometricPromptRequested &&
            AppLockPrefs.isBiometricEnabled(this) &&
            BiometricHelper.canAuthenticate(this)
        ) {
            biometricPromptRequested = true
            window.decorView.post { showBiometricPrompt() }
        }
    }

    private fun unlockAndFinish() {
        if (isFinishing) {
            return
        }
        AppLockController.unlockByLockScreen(this)
        finish()
    }

    private fun showBiometricPrompt() {
        if (isFinishing) {
            return
        }
        if (!BiometricHelper.canAuthenticate(this)) {
            Toast.makeText(this, "生物识别不可用，请使用 PIN 解锁", Toast.LENGTH_SHORT).show()
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    unlockAndFinish()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    when (errorCode) {
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_CANCELED,
                        -> Unit
                        else -> Toast.makeText(
                            this@LockActivity,
                            "生物识别不可用，请使用 PIN 解锁",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }

                override fun onAuthenticationFailed() {
                    // 识别失败，保留密码键盘供用户重试
                }
            },
        )
        biometricPrompt = prompt

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("应用锁")
            .setSubtitle("使用生物识别解锁")
            .setAllowedAuthenticators(BiometricHelper.AUTHENTICATORS)
            .setNegativeButtonText("使用 PIN")
            .setConfirmationRequired(false)
            .build()

        prompt.authenticate(info)
    }
}
