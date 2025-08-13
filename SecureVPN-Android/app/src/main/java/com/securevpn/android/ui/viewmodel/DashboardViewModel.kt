package com.securevpn.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.securevpn.android.data.model.VpnConnectionState
import com.securevpn.android.data.model.VpnServer
import com.securevpn.android.data.repository.VpnRepository
import com.securevpn.android.service.SecureVpnService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
    val connectionState: VpnConnectionState = VpnConnectionState.DISCONNECTED,
    val selectedServer: VpnServer? = null,
    val bytesIn: Long = 0L,
    val bytesOut: Long = 0L,
    val connectionDuration: Long = 0L,
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: VpnRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private var vpnService: SecureVpnService? = null

    init {
        loadSelectedServer()
    }

    fun setVpnService(service: SecureVpnService) {
        vpnService = service
        
        // Observe connection state
        viewModelScope.launch {
            service.connectionState.collect { state ->
                _uiState.update { it.copy(connectionState = state) }
            }
        }
        
        // Observe bytes in
        viewModelScope.launch {
            service.bytesIn.collect { bytes ->
                _uiState.update { it.copy(bytesIn = bytes) }
            }
        }
        
        // Observe bytes out
        viewModelScope.launch {
            service.bytesOut.collect { bytes ->
                _uiState.update { it.copy(bytesOut = bytes) }
            }
        }
    }

    fun connect() {
        val selectedServer = _uiState.value.selectedServer
        if (selectedServer == null) {
            _uiState.update { it.copy(error = "Please select a server first") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            
            try {
                // Create a client configuration for the selected server
                val result = repository.createClient(
                    userId = "default_user", // This should come from user preferences
                    serverId = selectedServer.id,
                    name = "Android Client - ${selectedServer.name}"
                )
                
                result.onSuccess { configuration ->
                    vpnService?.connectVpn(configuration)
                }.onError { error ->
                    _uiState.update { it.copy(error = error, isLoading = false) }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.message, isLoading = false) }
            }
        }
    }

    fun disconnect() {
        vpnService?.disconnectVpn()
    }

    fun showServerSelection() {
        // This would typically navigate to server selection screen
        // For now, we'll just load a default server
        viewModelScope.launch {
            repository.getServers().collect { result ->
                result.onSuccess { servers ->
                    if (servers.isNotEmpty()) {
                        val defaultServer = servers.first { it.isAvailable }
                        _uiState.update { it.copy(selectedServer = defaultServer) }
                    }
                }
            }
        }
    }

    private fun loadSelectedServer() {
        viewModelScope.launch {
            // Load the last selected server from preferences or database
            // For now, we'll load the first available server
            repository.getServers().collect { result ->
                result.onSuccess { servers ->
                    if (servers.isNotEmpty() && _uiState.value.selectedServer == null) {
                        val defaultServer = servers.first { it.isAvailable }
                        _uiState.update { it.copy(selectedServer = defaultServer) }
                    }
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}

