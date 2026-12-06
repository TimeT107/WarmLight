package com.limelight.ui.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.limelight.grid.AppGridAdapter
import com.limelight.grid.assets.CachedAppAssetLoader
import com.limelight.nvstream.http.NvApp

data class AppItem(
    val id: Int,
    val name: String,
    val running: Boolean,
    val hidden: Boolean,
    val app: NvApp,
)

class AppUiState {
    val items = mutableStateListOf<AppItem>()

    var hostName by mutableStateOf("")
    var loading by mutableStateOf(true)
    var detailsDialog by mutableStateOf<String?>(null)
    var loader by mutableStateOf<CachedAppAssetLoader?>(null)

    fun refreshFrom(adapter: AppGridAdapter) {
        loader = adapter.loader
        val newItems = (0 until adapter.itemCount).map { index ->
            val obj = adapter.getItemAt(index)
            AppItem(
                id = obj.app.appId,
                name = obj.app.appName,
                running = obj.isRunning,
                hidden = obj.isHidden,
                app = obj.app,
            )
        }
        items.clear()
        items.addAll(newItems)
        loading = false
    }

    fun updateHostName(name: String?) {
        hostName = name ?: ""
    }
}

interface AppActions {
    fun onBack()
    fun onStartApp(appId: Int)
    fun onResumeApp(appId: Int)
    fun onQuitApp(appId: Int)
    fun onQuitAndStart(appId: Int)
    fun onToggleHidden(appId: Int)
    fun onShowDetails(appId: Int)
    fun onCreateShortcut(appId: Int)
    fun onRefresh()
    fun onOpenSettings()
}
