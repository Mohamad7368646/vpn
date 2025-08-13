package com.securevpn.android.data.api

import com.securevpn.android.data.model.ApiResponse
import com.securevpn.android.data.model.VpnServer
import com.securevpn.android.data.model.VpnConfiguration
import com.securevpn.android.data.model.SystemStatus
import com.securevpn.android.data.model.User
import com.securevpn.android.data.model.CreateClientRequest
import retrofit2.Response
import retrofit2.http.*

interface SecureVpnApi {

    @GET("api/vpn/status")
    suspend fun getSystemStatus(): Response<ApiResponse<SystemStatus>>

    @GET("api/vpn/servers")
    suspend fun getServers(): Response<ApiResponse<List<VpnServer>>>

    @GET("api/vpn/servers/{id}")
    suspend fun getServer(@Path("id") serverId: String): Response<ApiResponse<VpnServer>>

    @POST("api/vpn/servers")
    suspend fun createServer(@Body server: VpnServer): Response<ApiResponse<VpnServer>>

    @POST("api/vpn/clients")
    suspend fun createClient(@Body request: CreateClientRequest): Response<ApiResponse<VpnConfiguration>>

    @GET("api/vpn/clients/{id}")
    suspend fun getClient(@Path("id") clientId: String): Response<ApiResponse<VpnConfiguration>>

    @GET("api/vpn/clients/{id}/config")
    suspend fun getClientConfig(@Path("id") clientId: String): Response<ApiResponse<String>>

    @GET("api/users/{id}/clients")
    suspend fun getUserClients(@Path("id") userId: String): Response<ApiResponse<List<VpnConfiguration>>>

    @POST("api/users")
    suspend fun createUser(@Body user: User): Response<ApiResponse<User>>

    @GET("api/users/{id}")
    suspend fun getUser(@Path("id") userId: String): Response<ApiResponse<User>>

    @PUT("api/users/{id}")
    suspend fun updateUser(@Path("id") userId: String, @Body user: User): Response<ApiResponse<User>>

    @DELETE("api/vpn/clients/{id}")
    suspend fun deleteClient(@Path("id") clientId: String): Response<ApiResponse<Unit>>

    @DELETE("api/vpn/servers/{id}")
    suspend fun deleteServer(@Path("id") serverId: String): Response<ApiResponse<Unit>>
}

data class ApiResponse<T>(
    val success: Boolean,
    val data: T?,
    val message: String?,
    val error: String?
)

data class SystemStatus(
    val totalServers: Int,
    val totalClients: Int,
    val activeConnections: Int,
    val systemUptime: String,
    val version: String
)

data class CreateClientRequest(
    val userId: String,
    val serverId: String,
    val name: String
)

data class User(
    val id: String,
    val username: String,
    val email: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = true
)

