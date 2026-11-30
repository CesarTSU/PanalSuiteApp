
package com.example.panalsuite.data.remote

import com.example.panalsuite.domain.model.Role
import com.example.panalsuite.domain.model.User
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.*

@Serializable
data class UserDto(
    val id: String,
    val username: String,
    val displayName: String,
    val role: String,
    val active: Boolean = true
) {
    fun toDomain() = User(
        id, username, displayName,
        Role.valueOf(role), active
    )
}

@Serializable
data class CreateUserRequest(
    val username: String,
    val displayName: String,
    val password: String,
    val role: String
)

@Serializable
data class RoleRequest(val role: String)

@Serializable
data class ActiveRequest(val active: Boolean)

interface UserApiService {

    @GET("users/me")
    suspend fun login(
        @Header("Authorization") auth: String
    ): UserDto

    @GET("users")
    suspend fun getUsers(
        @Header("Authorization") auth: String
    ): List<UserDto>

    @POST("users")
    suspend fun createUser(
        @Header("Authorization") auth: String,
        @Body request: CreateUserRequest
    ): UserDto

    @PATCH("users/{id}/role")
    suspend fun updateRole(
        @Header("Authorization") auth: String,
        @Path("id") id: String,
        @Body request: RoleRequest
    ): UserDto

    @PATCH("users/{id}/active")
    suspend fun updateActive(
        @Header("Authorization") auth: String,
        @Path("id") id: String,
        @Body request: ActiveRequest
    ): UserDto
}

object ApiClient {

    private val json = Json {
        ignoreUnknownKeys = true
    }

    fun create(baseUrl: String): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .addConverterFactory(
                json.asConverterFactory(
                    "application/json".toMediaType()
                )
            )
            .build()

    val users: UserApiService =
        create("http://10.0.2.2:8082/api/")
            .create(UserApiService::class.java)
}
