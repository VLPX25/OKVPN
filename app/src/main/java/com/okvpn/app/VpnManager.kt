package com.okvpn.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.BufferedReader
import java.io.StringReader

class OkTunnel(private val onStateChange: (Boolean) -> Unit) : Tunnel {
    private val mainHandler = Handler(Looper.getMainLooper())
    override fun getName(): String = "OKVPN_Tunnel"
    override fun onStateChange(newState: Tunnel.State) {
        val isUp = (newState == Tunnel.State.UP)
        mainHandler.post { onStateChange(isUp) }
    }
}

object VpnManager {
    private var backend: GoBackend? = null
    private var tunnel: OkTunnel? = null
    private var listener: ((Boolean) -> Unit)? = null

    fun init(context: Context, onStateChange: (Boolean) -> Unit) {
        listener = onStateChange
        if (backend == null) backend = GoBackend(context.applicationContext)
        if (tunnel == null) tunnel = OkTunnel { active -> listener?.invoke(active) }
        val isCurrentlyUp = try {
            backend?.getState(tunnel!!) == Tunnel.State.UP
        } catch (_: Exception) { false }
        onStateChange(isCurrentlyUp)
    }

    fun connect(configText: String) {
        val b = backend ?: return
        val t = tunnel ?: return
        val config = Config.parse(BufferedReader(StringReader(configText)))
        val state = b.setState(t, Tunnel.State.UP, config)
        Handler(Looper.getMainLooper()).post { listener?.invoke(state == Tunnel.State.UP) }
    }

    fun disconnect() {
        val b = backend ?: return
        val t = tunnel ?: return
        val state = b.setState(t, Tunnel.State.DOWN, null)
        Handler(Looper.getMainLooper()).post { listener?.invoke(state == Tunnel.State.UP) }
    }
}
