package com.limelight.security

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import com.limelight.ui.theme.MoonlightTheme
import com.limelight.utils.UiHelper

/**
 * 安全设置页（应用锁）。
 */
class SecurityActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiHelper.setLocale(this)

        val view = ComposeView(this)
        view.setContent {
            MoonlightTheme {
                SecurityScreen(onBack = { finish() })
            }
        }
        setContentView(view)
    }
}
