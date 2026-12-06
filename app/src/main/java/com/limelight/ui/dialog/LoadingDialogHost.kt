package com.limelight.ui.dialog

import android.app.Activity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limelight.ui.theme.MoonlightTheme

/**
 * 连接中/加载中的 MD3E 弹层。替换原先的 Android ProgressDialog，
 * 通过覆盖在 Activity 内容上的 ComposeView 展示，样式与 App 其余界面一致。
 */
class LoadingDialogHost(private val activity: Activity) {
    private var title by mutableStateOf("")
    private var message by mutableStateOf("")
    private var cancelable by mutableStateOf(false)
    private var cancelAction by mutableStateOf<Runnable?>(null)
    private var view: ComposeView? = null
    private var showing = false

    fun show(titleText: String, messageText: String, canCancel: Boolean, onCancel: Runnable?) {
        title = titleText
        message = messageText
        cancelable = canCancel
        cancelAction = onCancel
        showing = true

        if (view != null) {
            return
        }
        activity.runOnUiThread {
            if (activity.isFinishing || activity.isDestroyed || view != null) {
                return@runOnUiThread
            }
            val compose = ComposeView(activity)
            compose.setContent {
                MoonlightTheme(darkTheme = true, dynamicColor = false) {
                    LoadingDialogContent(
                        title = title,
                        message = message,
                        cancelable = cancelable,
                        onCancel = cancelAction,
                    )
                }
            }
            compose.elevation = 40f
            val root = activity.findViewById<ViewGroup>(android.R.id.content)
            root.addView(
                compose,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
            compose.bringToFront()
            view = compose
        }
    }

    fun updateMessage(text: String) {
        message = text
    }

    fun dismiss() {
        showing = false
        activity.runOnUiThread {
            view?.let { compose ->
                (compose.parent as? ViewGroup)?.removeView(compose)
            }
            view = null
        }
    }

    fun isShowing(): Boolean = showing
}

@Composable
private fun LoadingDialogContent(
    title: String,
    message: String,
    cancelable: Boolean,
    onCancel: Runnable?,
) {
    BackHandler(enabled = cancelable) {
        onCancel?.run()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {},
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 3.dp,
            modifier = Modifier
                .padding(28.dp)
                .widthIn(min = 280.dp, max = 440.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (title.isNotEmpty()) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(30.dp),
                        strokeWidth = 3.dp,
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
