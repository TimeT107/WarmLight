package com.limelight.ui.settings

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import com.limelight.ui.theme.MoonlightTheme

object SettingsScreenHost {
    @JvmStatic
    fun create(activity: ComponentActivity, state: SettingsState, onBack: Runnable): View {
        val view = ComposeView(activity)
        view.setContent {
            MoonlightTheme {
                SettingsScreen(state = state, onBack = { onBack.run() })
            }
        }
        return view
    }
}
