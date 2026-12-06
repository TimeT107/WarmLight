package com.tailscale.ipn

import android.content.Context
import android.net.Uri
import com.tailscale.ipn.ui.localapi.Client
import com.tailscale.ipn.ui.model.Ipn
import com.tailscale.ipn.ui.notifier.Notifier
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * A peer exposed to the Moonlight host app so features like SMB browsing can
 * pre-fill Tailscale addresses without duplicating netmap logic.
 */
data class TailscalePeer(
    @JvmField val name: String,
    @JvmField val ipv4: String,
    @JvmField val os: String,
    @JvmField val online: Boolean,
    @JvmField val stableId: String,
)

/**
 * Small facade for the Moonlight host app so it can start the VPN and read
 * Tailscale peers without directly referencing libtailscale types.
 */
object TailscaleBridge {
    @JvmStatic
    fun startVpn() {
        runCatching { App.get().startVPN() }
    }

    @JvmStatic
    fun stopVpn() {
        runCatching { App.get().stopVPN() }
    }

    /**
     * True while the Tailscale VPN interface is up. Notifier 状态在本进程刚启动时
     * 可能还是 NoState/Stopped，因此同时参考 IPNService 建立隧道后写入的 vpnActive。
     */
    @JvmStatic
    fun isVpnRunning(): Boolean {
        val state = runCatching { Notifier.state.value }.getOrNull()
        if (state == Ipn.State.Starting || state == Ipn.State.Running) {
            return true
        }
        return runCatching { App.get().getAppScopedViewModel().vpnActive.value }
            .getOrDefault(false)
    }

    /**
     * 带 Context 的版本，额外用系统 VPN 网络兜底，避免 Tailscale 内部状态未同步时
     * 首页开关显示成关闭。
     */
    @JvmStatic
    fun isVpnRunning(context: Context): Boolean {
        if (isVpnRunning()) {
            return true
        }
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
                as android.net.ConnectivityManager
            cm.allNetworks.any { network ->
                val caps = cm.getNetworkCapabilities(network) ?: return@any false
                caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)
            }
        }.getOrDefault(false)
    }

    /**
     * Returns IPv4 addresses of peers in the current tailnet. The list is empty
     * until the Tailscale backend is logged in and has received its netmap.
     */
    @JvmStatic
    fun getPeers(): List<TailscalePeer> {
        val netmap = runCatching { Notifier.netmap.value }.getOrNull() ?: return emptyList()
        val selfStableId = netmap.SelfNode.StableID
        return netmap.Peers.orEmpty()
            .asSequence()
            .filter { it.StableID != selfStableId }
            .mapNotNull { node ->
                val ipv4 = node.primaryIPv4Address ?: return@mapNotNull null
                TailscalePeer(
                    name = (node.ComputedName ?: node.Name).trimEnd('.'),
                    ipv4 = ipv4,
                    os = node.Hostinfo.OS ?: "",
                    online = node.Online == true,
                    stableId = node.StableID ?: "",
                )
            }
            .sortedBy { it.name.lowercase() }
            .toList()
    }

    /**
     * Sends a local file to a peer using Taildrop. The PC must be running
     * Tailscale and be logged into the same tailnet.
     */
    @JvmStatic
    fun sendFileToPeer(
        context: Context,
        peerStableId: String,
        file: File,
        displayName: String,
        callback: (Boolean, String?) -> Unit,
    ) {
        if (peerStableId.isBlank()) {
            callback(false, "设备标识无效")
            return
        }
        if (!file.exists() || file.length() <= 0) {
            callback(false, "文件不存在")
            return
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val outgoing = Ipn.OutgoingFile(Name = displayName, DeclaredSize = file.length())
        outgoing.uri = Uri.fromFile(file)
        val prepared = outgoing.prepare(peerStableId)

        Client(scope).putTaildropFiles(context, peerStableId, listOf(prepared)) { result ->
            result.onSuccess { callback(true, null) }
                .onFailure { callback(false, it.message) }
            scope.cancel()
        }
    }
}
