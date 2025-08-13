package com.securevpn.android.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.securevpn.android.R
import com.securevpn.android.data.model.VpnConnectionState
import com.securevpn.android.ui.component.ConnectionStatsCard
import com.securevpn.android.ui.component.ServerInfoCard
import com.securevpn.android.ui.theme.*
import com.securevpn.android.ui.viewmodel.DashboardViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // App Title
        Text(
            text = stringResource(R.string.dashboard_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 16.dp)
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        // Connection Status Circle
        Box(
            modifier = Modifier
                .size(200.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier.fillMaxSize(),
                colors = CardDefaults.cardColors(
                    containerColor = when (uiState.connectionState) {
                        VpnConnectionState.CONNECTED -> ConnectedGreen
                        VpnConnectionState.CONNECTING, VpnConnectionState.RECONNECTING -> ConnectingYellow
                        VpnConnectionState.DISCONNECTING -> DisconnectedRed
                        VpnConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.surfaceVariant
                    }
                )
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PowerSettingsNew,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = Color.White
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = when (uiState.connectionState) {
                            VpnConnectionState.CONNECTED -> stringResource(R.string.connection_status_connected)
                            VpnConnectionState.CONNECTING -> stringResource(R.string.connection_status_connecting)
                            VpnConnectionState.DISCONNECTING -> stringResource(R.string.connection_status_disconnecting)
                            VpnConnectionState.RECONNECTING -> stringResource(R.string.connection_status_reconnecting)
                            VpnConnectionState.DISCONNECTED -> stringResource(R.string.connection_status_disconnected)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        
        // Connect/Disconnect Button
        Button(
            onClick = {
                if (uiState.connectionState == VpnConnectionState.CONNECTED) {
                    viewModel.disconnect()
                } else {
                    viewModel.connect()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            enabled = uiState.connectionState != VpnConnectionState.CONNECTING && 
                     uiState.connectionState != VpnConnectionState.DISCONNECTING,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (uiState.connectionState == VpnConnectionState.CONNECTED) {
                    DisconnectedRed
                } else {
                    SecurePurple
                }
            )
        ) {
            Text(
                text = if (uiState.connectionState == VpnConnectionState.CONNECTED) {
                    stringResource(R.string.btn_disconnect)
                } else {
                    stringResource(R.string.btn_connect)
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Server Selection Button
        if (uiState.connectionState == VpnConnectionState.DISCONNECTED) {
            OutlinedButton(
                onClick = { viewModel.showServerSelection() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.btn_select_server))
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Current Server Info
        uiState.selectedServer?.let { server ->
            ServerInfoCard(
                server = server,
                modifier = Modifier.fillMaxWidth()
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Connection Stats
        if (uiState.connectionState == VpnConnectionState.CONNECTED) {
            ConnectionStatsCard(
                bytesIn = uiState.bytesIn,
                bytesOut = uiState.bytesOut,
                connectionDuration = uiState.connectionDuration,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

