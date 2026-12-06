package com.limelight.ui.app

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import com.limelight.ui.theme.MoonlightTheme

object AppScreenHost {
    @JvmStatic
    fun create(activity: ComponentActivity, state: AppUiState, actions: AppActions): View {
        val view = ComposeView(activity)
        view.setContent {
            MoonlightTheme {
                AppScreen(state = state, actions = actions)
            }
        }
        return view
    }
}
