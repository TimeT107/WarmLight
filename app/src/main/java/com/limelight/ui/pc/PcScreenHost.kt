package com.limelight.ui.pc

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import com.limelight.ui.theme.MoonlightTheme

object PcScreenHost {
    @JvmStatic
    fun create(activity: ComponentActivity, state: PcUiState, actions: PcActions): View {
        val view = ComposeView(activity)
        view.setContent {
            MoonlightTheme {
                PcScreen(state = state, actions = actions)
            }
        }
        return view
    }
}
