package com.limelight.preferences

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.limelight.ui.settings.SettingsScreenHost
import com.limelight.ui.settings.SettingsState
import com.limelight.utils.UiHelper

class StreamSettings : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        UiHelper.setLocale(this)
        UiHelper.notifyNewRootView(this)

        val state = SettingsState(this)
        setContentView(SettingsScreenHost.create(this, state, Runnable { finish() }))
    }
}
