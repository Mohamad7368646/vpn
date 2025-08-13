package com.securevpn.android.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Binder
import android.os.IBinder
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.securevpn.android.R
import com.securevpn.android.SecureVpnApplication
import com.securevpn.android.data.model.VpnConfiguration
import com.securevpn.android.data.model.VpnConnectionState
import com.securevpn.android.ui.MainActivity
import com.wireguard.android.backend.GoBackend
import com.wireguard.config.Config
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SecureVpnService : VpnService() {

    companion object {
        private const val VPN_NOTIFICATION_ID = 1001
        const val ACTION_CONNECT = "com.securevpn.android.CONNECT"
        const val ACTION_DISCONNECT = "com.securevpn.android.DISCONNECT"
        const val EXTRA_CONFIG = "vpn_config"
    }

    @Inject
    lateinit var goBackend: GoBackend

    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private var vpnInterface: ParcelFileDescriptor? = null
    private var currentConfig: VpnConfiguration? = null

    private val _connectionState = MutableStateFlow(VpnConnectionState.DISCONNECTED)
    val connectionState: StateFlow<VpnConnectionState> = _connectionState.asStateFlow()

    private val _bytesIn = MutableStateFlow(0L)
    val bytesIn: StateFlow<Long> = _bytesIn.asStateFlow()

    private val _bytesOut = MutableStateFlow(0L)
    val bytesOut: StateFlow<Long> = _bytesOut.asStateFlow()

    inner class VpnServiceBinder : Binder() {
        fun getService(): SecureVpnService = this@SecureVpnService
    }

    private val binder = VpnServiceBinder()

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CONNECT -> {
                val config = intent.getParcelableExtra<VpnConfiguration>(EXTRA_CONFIG)
                config?.let { connectVpn(it) }
            }
            ACTION_DISCONNECT -> {
                disconnectVpn()
            }
        }
        return START_STICKY
    }

    fun connectVpn(config: VpnConfiguration) {
        serviceScope.launch {
            try {
                _connectionState.value = VpnConnectionState.CONNECTING
                currentConfig = config

                // Create VPN interface
                val builder = Builder()
                    .setSession("SecureVPN")
                    .addAddress(config.clientAddress, 24)
                    .addDnsServer(config.dnsServer1)
                    .addDnsServer(config.dnsServer2)
                    .addRoute("0.0.0.0", 0)
                    .setMtu(1420)
                    .setBlocking(false)

                vpnInterface = builder.establish()

                if (vpnInterface != null) {
                    // Start WireGuard tunnel
                    val wireGuardConfig = Config.parse(config.toWireGuardConfig())
                    goBackend.setState(
                        tunnel = null, // We'll implement tunnel management
                        state = com.wireguard.android.backend.Tunnel.State.UP,
                        config = wireGuardConfig
                    )

                    _connectionState.value = VpnConnectionState.CONNECTED
                    startForeground(VPN_NOTIFICATION_ID, createNotification())
                    
                    // Start monitoring connection
                    startConnectionMonitoring()
                } else {
                    _connectionState.value = VpnConnectionState.DISCONNECTED
                }
            } catch (e: Exception) {
                _connectionState.value = VpnConnectionState.DISCONNECTED
                // Log error
            }
        }
    }

    fun disconnectVpn() {
        serviceScope.launch {
            try {
                _connectionState.value = VpnConnectionState.DISCONNECTING

                // Stop WireGuard tunnel
                goBackend.setState(
                    tunnel = null,
                    state = com.wireguard.android.backend.Tunnel.State.DOWN,
                    config = null
                )

                // Close VPN interface
                vpnInterface?.close()
                vpnInterface = null
                currentConfig = null

                _connectionState.value = VpnConnectionState.DISCONNECTED
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            } catch (e: Exception) {
                // Log error
                _connectionState.value = VpnConnectionState.DISCONNECTED
            }
        }
    }

    private fun startConnectionMonitoring() {
        serviceScope.launch {
            // Implement connection monitoring logic
            // Update _bytesIn and _bytesOut periodically
        }
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = Intent(this, SecureVpnService::class.java).apply {
            action = ACTION_DISCONNECT
        }
        val disconnectPendingIntent = PendingIntent.getService(
            this, 0, disconnectIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, SecureVpnApplication.VPN_NOTIFICATION_CHANNEL_ID)
            .setContentTitle("SecureVPN Connected")
            .setContentText(currentConfig?.serverName ?: "Unknown Server")
            .setSmallIcon(R.drawable.ic_vpn_key)
            .setContentIntent(pendingIntent)
            .addAction(
                R.drawable.ic_close,
                "Disconnect",
                disconnectPendingIntent
            )
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        disconnectVpn()
    }
}

