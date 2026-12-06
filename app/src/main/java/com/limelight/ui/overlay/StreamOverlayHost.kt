package com.limelight.ui.overlay

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import com.limelight.ui.theme.MoonlightTheme

/**
 * Container that lets a View.OnTouchListener claim gestures before the inner
 * ComposeView sees them. Otherwise the Compose clickable consumes touch events
 * and the host cannot drag the FAB.
 */
class FabTouchContainer(context: Context) : FrameLayout(context) {
    private var touchHandler: View.OnTouchListener? = null

    fun setTouchHandler(listener: View.OnTouchListener?) {
        touchHandler = listener
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (touchHandler?.onTouch(this, ev) == true) {
            return true
        }
        return super.dispatchTouchEvent(ev)
    }
}

object StreamOverlayHost {
    @JvmStatic
    fun createFab(activity: ComponentActivity, onClick: Runnable): View {
        val container = FabTouchContainer(activity)
        val content = ComposeView(activity)
        content.setContent {
            MoonlightTheme(darkTheme = true, dynamicColor = false) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    StreamFab(onClick = { onClick.run() })
                }
            }
        }
        container.addView(
            content,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        return container
    }

    @JvmStatic
    fun createPanel(
        activity: ComponentActivity,
        state: StreamOverlayState,
        actions: StreamOverlayActions,
    ): View {
        val view = ComposeView(activity)
        view.setContent {
            MoonlightTheme(darkTheme = true, dynamicColor = false) {
                StreamPanel(state = state, actions = actions)
            }
        }
        return view
    }
}
