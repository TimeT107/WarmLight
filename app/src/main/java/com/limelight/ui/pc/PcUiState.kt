package com.limelight.ui.pc

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.limelight.nvstream.http.ComputerDetails
import com.limelight.nvstream.http.PairingManager.PairState
import com.tailscale.ipn.TailscalePeer

data class PcItem(
    val uuid: String,
    val name: String,
    val state: ComputerDetails.State,
    val paired: Boolean,
    val runningGameId: Int,
    val nvidiaServer: Boolean,
    val thumbnailPath: String? = null,
    val host: String = "",
    val tailscaleOnline: Boolean = false,
)

data class TailscaleDeviceUi(
    val name: String,
    val host: String,
    val os: String,
    val online: Boolean,
)

data class PcDetailsDialog(val title: String, val text: String)

/**
 * 主机列表页的 Compose 状态。Java 侧的 PcView 负责把 ComputerManagerService
 * 的回调写入这里，Compose 只做展示与事件上报。
 */
class PcUiState {
    val items = mutableStateListOf<PcItem>()
    val tailscaleDevices = mutableStateListOf<TailscaleDeviceUi>()

    private var tailscalePeers: List<TailscalePeer> = emptyList()

    var searching by mutableStateOf(true)
    var pairingPin by mutableStateOf<String?>(null)
    var detailsDialog by mutableStateOf<PcDetailsDialog?>(null)
    var tailscaleEnabled by mutableStateOf(false)

    fun update(details: ComputerDetails, thumbnailPath: String? = null) {
        val host = sequenceOf(
            details.activeAddress,
            details.localAddress,
            details.remoteAddress,
            details.manualAddress,
        ).mapNotNull { it?.address }
            .firstOrNull { it.isNotBlank() && !it.contains(":") } ?: ""
        val name = details.name ?: details.uuid
        val peer = tailscalePeers.firstOrNull {
            it.ipv4 == host || it.name.equals(name, ignoreCase = true)
        }
        val item = PcItem(
            uuid = details.uuid,
            name = name,
            state = details.state,
            paired = details.pairState == PairState.PAIRED,
            runningGameId = details.runningGameId,
            nvidiaServer = details.nvidiaServer,
            thumbnailPath = thumbnailPath,
            host = host,
            tailscaleOnline = peer?.online == true,
        )
        val index = items.indexOfFirst { it.uuid == item.uuid }
        if (index >= 0) items[index] = item else items.add(item)
        searching = false
        rebuildTailscaleDevices()
    }

    fun setTailscalePeers(peers: List<TailscalePeer>) {
        tailscalePeers = peers
        for (index in items.indices) {
            val item = items[index]
            val peer = peers.firstOrNull {
                it.ipv4 == item.host || it.name.equals(item.name, ignoreCase = true)
            }
            items[index] = item.copy(tailscaleOnline = peer?.online == true)
        }
        rebuildTailscaleDevices()
    }

    private fun rebuildTailscaleDevices() {
        val knownHosts = items.map { it.host }.filter { it.isNotEmpty() }.toSet()
        val knownNames = items.map { it.name.lowercase() }.toSet()
        tailscaleDevices.clear()
        tailscaleDevices.addAll(
            tailscalePeers
                .filter { peer ->
                    (peer.os.isBlank() || peer.os.equals("windows", ignoreCase = true)) &&
                            peer.ipv4 !in knownHosts &&
                            peer.name.lowercase() !in knownNames
                }
                .map {
                    TailscaleDeviceUi(
                        name = it.name,
                        host = it.ipv4,
                        os = it.os,
                        online = it.online,
                    )
                },
        )
    }

    fun remove(uuid: String) {
        items.removeAll { it.uuid == uuid }
    }

    fun isSearching() = searching
}

interface PcActions {
    fun onOpenSettings()
    fun onOpenHelp()
    fun onOpenTailscale()
    fun onToggleTailscale()
    fun onOpenFileTransfer()
    fun onOpenFiles(uuid: String)
    fun onOpenFilesByHost(host: String, name: String)
    fun onAddHost()
    fun onPair(uuid: String)
    fun onUnpair(uuid: String)
    fun onWakeOnLan(uuid: String)
    fun onDelete(uuid: String)
    fun onResume(uuid: String)
    fun onOpenMouseMode(uuid: String)
    fun onQuit(uuid: String)
    fun onOpenAppList(uuid: String, showHidden: Boolean)
    fun onShowDetails(uuid: String)
    fun onTestNetwork()
    fun onGameStreamEol()
    fun onRefresh()
}
