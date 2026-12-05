package com.okvpn.app

import android.content.Context
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.BufferedReader
import java.io.StringReader

class OkTunnel(private val onStateChange: (Boolean) -> Unit) : Tunnel {
    override fun getName(): String = "OKVPN_Tunnel"
    override fun onStateChange(newState: Tunnel.State) { onStateChange(newState == Tunnel.State.UP) }
}

object VpnManager {
    private var backend: GoBackend? = null
    private var tunnel: OkTunnel? = null

    fun init(context: Context, onStateChange: (Boolean) -> Unit) {
        if (backend == null) backend = GoBackend(context.applicationContext)
        if (tunnel == null) tunnel = OkTunnel(onStateChange)
    }

    fun connect(configText: String) {
        val config = Config.parse(BufferedReader(StringReader(configText)))
        backend?.setState(tunnel ?: return, Tunnel.State.UP, config)
    }

    fun disconnect() {
        backend?.setState(tunnel ?: return, Tunnel.State.DOWN, null)
    }
}
