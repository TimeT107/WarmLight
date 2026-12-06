package com.limelight.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.preference.PreferenceManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import com.limelight.ui.share.PcInstallerShare
import com.limelight.ui.theme.MoonlightTheme

class OnboardingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val view = ComposeView(this)
        view.setContent {
            MoonlightTheme {
                var tailscaleEnabled by remember { mutableStateOf(false) }
                BackHandler { finishOnboarding(tailscaleEnabled) }
                OnboardingScreen(
                    tailscaleEnabled = tailscaleEnabled,
                    onTailscaleChange = { tailscaleEnabled = it },
                    onShareSunshine = {
                        PcInstallerShare.share(this, PcInstallerShare.installers[0])
                    },
                    onShareTailscale = {
                        PcInstallerShare.share(this, PcInstallerShare.installers[1])
                    },
                    onFinish = { finishOnboarding(tailscaleEnabled) },
                )
            }
        }
        setContentView(view)
    }

    private fun finishOnboarding(tailscaleEnabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(this)
            .edit()
            .putBoolean(KEY_ONBOARDING_DONE, true)
            .putBoolean(KEY_TAILSCALE_ENABLED, tailscaleEnabled)
            .apply()

        if (tailscaleEnabled) {
            runCatching {
                startActivity(Intent(this, com.tailscale.ipn.MainActivity::class.java))
            }
        }
        finish()
    }

    companion object {
        const val KEY_ONBOARDING_DONE = "onboarding_completed"
        const val KEY_TAILSCALE_ENABLED = "onboarding_tailscale_enabled"
    }
}
