package com.securevpn.android.data.repository

import com.securevpn.android.data.api.SecureVpnApi
import com.securevpn.android.data.api.CreateClientRequest
import com.securevpn.android.data.api.SystemStatus
import com.securevpn.android.data.api.User
import com.securevpn.android.data.local.VpnDatabase
import com.securevpn.android.data.local.entity.VpnConfigurationEntity
import com.securevpn.android.data.local.entity.VpnServerEntity
import com.securevpn.android.data.model.VpnConfiguration
import com.securevpn.android.data.model.VpnServer
import com.securevpn.android.util.NetworkResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VpnRepository @Inject constructor(
    private val api: SecureVpnApi,
    private val database: VpnDatabase
) {

    // Server operations
    fun getServers(): Flow<NetworkResult<List<VpnServer>>> = flow {
        emit(NetworkResult.Loading())
        
        try {
            // First emit cached data
            val cachedServers = database.serverDao().getAllServers().map { entities ->
                entities.map { it.toVpnServer() }
            }
            
            cachedServers.collect { servers ->
                if (servers.isNotEmpty()) {
                    emit(NetworkResult.Success(servers))
                }
            }
            
            // Then fetch from API
            val response = api.getServers()
            if (response.isSuccessful && response.body()?.success == true) {
                val servers = response.body()?.data ?: emptyList()
                
                // Cache the servers
                database.serverDao().deleteAllServers()
                database.serverDao().insertServers(servers.map { it.toEntity() })
                
                emit(NetworkResult.Success(servers))
            } else {
                emit(NetworkResult.Error(response.body()?.error ?: "Failed to fetch servers"))
            }
        } catch (e: Exception) {
            emit(NetworkResult.Error(e.message ?: "Network error"))
        }
    }

    suspend fun getServer(serverId: String): NetworkResult<VpnServer> {
        return try {
            val response = api.getServer(serverId)
            if (response.isSuccessful && response.body()?.success == true) {
                val server = response.body()?.data
                if (server != null) {
                    NetworkResult.Success(server)
                } else {
                    NetworkResult.Error("Server not found")
                }
            } else {
                NetworkResult.Error(response.body()?.error ?: "Failed to fetch server")
            }
        } catch (e: Exception) {
            NetworkResult.Error(e.message ?: "Network error")
        }
    }

    // Configuration operations
    fun getConfigurations(): Flow<List<VpnConfiguration>> {
        return database.configurationDao().getAllConfigurations()
            .map { entities -> entities.map { it.toVpnConfiguration() } }
    }

    suspend fun saveConfiguration(configuration: VpnConfiguration) {
        database.configurationDao().insertConfiguration(configuration.toEntity())
    }

    suspend fun deleteConfiguration(configurationId: String) {
        database.configurationDao().deleteConfiguration(configurationId)
    }

    suspend fun getConfiguration(configurationId: String): VpnConfiguration? {
        return database.configurationDao().getConfiguration(configurationId)?.toVpnConfiguration()
    }

    // Client operations with backend
    suspend fun createClient(userId: String, serverId: String, name: String): NetworkResult<VpnConfiguration> {
        return try {
            val request = CreateClientRequest(userId, serverId, name)
            val response = api.createClient(request)
            
            if (response.isSuccessful && response.body()?.success == true) {
                val configuration = response.body()?.data
                if (configuration != null) {
                    // Save to local database
                    saveConfiguration(configuration)
                    NetworkResult.Success(configuration)
                } else {
                    NetworkResult.Error("Invalid configuration received")
                }
            } else {
                NetworkResult.Error(response.body()?.error ?: "Failed to create client")
            }
        } catch (e: Exception) {
            NetworkResult.Error(e.message ?: "Network error")
        }
    }

    suspend fun getClientConfig(clientId: String): NetworkResult<String> {
        return try {
            val response = api.getClientConfig(clientId)
            if (response.isSuccessful && response.body()?.success == true) {
                val config = response.body()?.data
                if (config != null) {
                    NetworkResult.Success(config)
                } else {
                    NetworkResult.Error("Configuration not found")
                }
            } else {
                NetworkResult.Error(response.body()?.error ?: "Failed to fetch configuration")
            }
        } catch (e: Exception) {
            NetworkResult.Error(e.message ?: "Network error")
        }
    }

    // System status
    suspend fun getSystemStatus(): NetworkResult<SystemStatus> {
        return try {
            val response = api.getSystemStatus()
            if (response.isSuccessful && response.body()?.success == true) {
                val status = response.body()?.data
                if (status != null) {
                    NetworkResult.Success(status)
                } else {
                    NetworkResult.Error("Status not available")
                }
            } else {
                NetworkResult.Error(response.body()?.error ?: "Failed to fetch status")
            }
        } catch (e: Exception) {
            NetworkResult.Error(e.message ?: "Network error")
        }
    }

    // User operations
    suspend fun createUser(username: String, email: String): NetworkResult<User> {
        return try {
            val user = User(
                id = System.currentTimeMillis().toString(),
                username = username,
                email = email
            )
            val response = api.createUser(user)
            
            if (response.isSuccessful && response.body()?.success == true) {
                val createdUser = response.body()?.data
                if (createdUser != null) {
                    NetworkResult.Success(createdUser)
                } else {
                    NetworkResult.Error("Failed to create user")
                }
            } else {
                NetworkResult.Error(response.body()?.error ?: "Failed to create user")
            }
        } catch (e: Exception) {
            NetworkResult.Error(e.message ?: "Network error")
        }
    }

    suspend fun getUserClients(userId: String): NetworkResult<List<VpnConfiguration>> {
        return try {
            val response = api.getUserClients(userId)
            if (response.isSuccessful && response.body()?.success == true) {
                val configurations = response.body()?.data ?: emptyList()
                
                // Save to local database
                configurations.forEach { saveConfiguration(it) }
                
                NetworkResult.Success(configurations)
            } else {
                NetworkResult.Error(response.body()?.error ?: "Failed to fetch user clients")
            }
        } catch (e: Exception) {
            NetworkResult.Error(e.message ?: "Network error")
        }
    }
}

// Extension functions for entity conversion
private fun VpnServer.toEntity(): VpnServerEntity {
    return VpnServerEntity(
        id = id,
        name = name,
        location = location,
        country = country,
        endpoint = endpoint,
        port = port,
        publicKey = publicKey,
        loadPercentage = loadPercentage,
        currentClients = currentClients,
        maxClients = maxClients,
        isActive = isActive,
        ping = ping,
        flagEmoji = flagEmoji
    )
}

private fun VpnServerEntity.toVpnServer(): VpnServer {
    return VpnServer(
        id = id,
        name = name,
        location = location,
        country = country,
        endpoint = endpoint,
        port = port,
        publicKey = publicKey,
        loadPercentage = loadPercentage,
        currentClients = currentClients,
        maxClients = maxClients,
        isActive = isActive,
        ping = ping,
        flagEmoji = flagEmoji
    )
}

private fun VpnConfiguration.toEntity(): VpnConfigurationEntity {
    return VpnConfigurationEntity(
        id = id,
        name = name,
        serverName = serverName,
        serverLocation = serverLocation,
        serverEndpoint = serverEndpoint,
        serverPort = serverPort,
        serverPublicKey = serverPublicKey,
        clientPrivateKey = clientPrivateKey,
        clientPublicKey = clientPublicKey,
        clientAddress = clientAddress,
        dnsServer1 = dnsServer1,
        dnsServer2 = dnsServer2,
        allowedIPs = allowedIPs,
        persistentKeepalive = persistentKeepalive,
        mtu = mtu,
        createdAt = createdAt,
        isActive = isActive
    )
}

private fun VpnConfigurationEntity.toVpnConfiguration(): VpnConfiguration {
    return VpnConfiguration(
        id = id,
        name = name,
        serverName = serverName,
        serverLocation = serverLocation,
        serverEndpoint = serverEndpoint,
        serverPort = serverPort,
        serverPublicKey = serverPublicKey,
        clientPrivateKey = clientPrivateKey,
        clientPublicKey = clientPublicKey,
        clientAddress = clientAddress,
        dnsServer1 = dnsServer1,
        dnsServer2 = dnsServer2,
        allowedIPs = allowedIPs,
        persistentKeepalive = persistentKeepalive,
        mtu = mtu,
        createdAt = createdAt,
        isActive = isActive
    )
}

