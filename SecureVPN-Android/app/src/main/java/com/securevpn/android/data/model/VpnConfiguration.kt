package com.securevpn.android.data.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class VpnConfiguration(
    val id: String,
    val name: String,
    val serverName: String,
    val serverLocation: String,
    val serverEndpoint: String,
    val serverPort: Int,
    val serverPublicKey: String,
    val clientPrivateKey: String,
    val clientPublicKey: String,
    val clientAddress: String,
    val dnsServer1: String = "8.8.8.8",
    val dnsServer2: String = "8.8.4.4",
    val allowedIPs: String = "0.0.0.0/0",
    val persistentKeepalive: Int = 25,
    val mtu: Int = 1420,
    val createdAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = true
) : Parcelable {

    fun toWireGuardConfig(): String {
        return """
            [Interface]
            PrivateKey = $clientPrivateKey
            Address = $clientAddress/24
            DNS = $dnsServer1, $dnsServer2
            MTU = $mtu

            [Peer]
            PublicKey = $serverPublicKey
            Endpoint = $serverEndpoint:$serverPort
            AllowedIPs = $allowedIPs
            PersistentKeepalive = $persistentKeepalive
        """.trimIndent()
    }

    companion object {
        fun fromWireGuardConfig(configText: String, name: String = "Imported Config"): VpnConfiguration? {
            return try {
                val lines = configText.lines().map { it.trim() }
                var privateKey = ""
                var address = ""
                var dns1 = "8.8.8.8"
                var dns2 = "8.8.4.4"
                var publicKey = ""
                var endpoint = ""
                var allowedIPs = "0.0.0.0/0"
                var keepalive = 25
                var mtu = 1420

                var currentSection = ""
                for (line in lines) {
                    when {
                        line.startsWith("[Interface]") -> currentSection = "interface"
                        line.startsWith("[Peer]") -> currentSection = "peer"
                        line.contains("=") -> {
                            val (key, value) = line.split("=", limit = 2).map { it.trim() }
                            when (currentSection) {
                                "interface" -> when (key.lowercase()) {
                                    "privatekey" -> privateKey = value
                                    "address" -> address = value.split("/")[0]
                                    "dns" -> {
                                        val dnsServers = value.split(",").map { it.trim() }
                                        if (dnsServers.isNotEmpty()) dns1 = dnsServers[0]
                                        if (dnsServers.size > 1) dns2 = dnsServers[1]
                                    }
                                    "mtu" -> mtu = value.toIntOrNull() ?: 1420
                                }
                                "peer" -> when (key.lowercase()) {
                                    "publickey" -> publicKey = value
                                    "endpoint" -> endpoint = value
                                    "allowedips" -> allowedIPs = value
                                    "persistentkeepalive" -> keepalive = value.toIntOrNull() ?: 25
                                }
                            }
                        }
                    }
                }

                val (serverEndpoint, serverPort) = if (endpoint.contains(":")) {
                    val parts = endpoint.split(":")
                    parts[0] to (parts[1].toIntOrNull() ?: 51820)
                } else {
                    endpoint to 51820
                }

                VpnConfiguration(
                    id = System.currentTimeMillis().toString(),
                    name = name,
                    serverName = name,
                    serverLocation = "Unknown",
                    serverEndpoint = serverEndpoint,
                    serverPort = serverPort,
                    serverPublicKey = publicKey,
                    clientPrivateKey = privateKey,
                    clientPublicKey = "", // Will be generated
                    clientAddress = address,
                    dnsServer1 = dns1,
                    dnsServer2 = dns2,
                    allowedIPs = allowedIPs,
                    persistentKeepalive = keepalive,
                    mtu = mtu
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}

enum class VpnConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING,
    RECONNECTING
}

data class VpnServer(
    val id: String,
    val name: String,
    val location: String,
    val country: String,
    val endpoint: String,
    val port: Int,
    val publicKey: String,
    val loadPercentage: Int,
    val currentClients: Int,
    val maxClients: Int,
    val isActive: Boolean,
    val ping: Int? = null,
    val flagEmoji: String = ""
) {
    val isAvailable: Boolean
        get() = isActive && currentClients < maxClients

    val loadColor: String
        get() = when {
            loadPercentage < 50 -> "green"
            loadPercentage < 80 -> "yellow"
            else -> "red"
        }
}

