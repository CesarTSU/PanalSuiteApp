
package com.example.panalsuite.data.repository

import com.example.panalsuite.data.remote.*
import com.example.panalsuite.domain.model.*
import com.example.panalsuite.domain.repository.UserAdminRepository
import com.example.panalsuite.domain.security.AccessPolicy
import com.example.panalsuite.domain.security.Permission
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*

class RemoteUserAdminRepository(
    private val api: UserApiService,
    private val auth: RemoteAuthRepository
) : UserAdminRepository {

    private val revision = MutableStateFlow(0)
    private val parameters = MutableStateFlow(SimulatedParameters())

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeUsers(): Flow<List<User>> =
        combine(auth.currentUser, revision) { user, _ -> user }
            .mapLatest { user ->
                if (AccessPolicy.has(user, Permission.MANAGE_USERS)) {
                    try {
                        api.getUsers(auth.authorization())
                            .map { it.toDomain() }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        emptyList()
                    }
                } else {
                    emptyList()
                }
            }

    override fun observeParameters(): Flow<SimulatedParameters> =
        combine(parameters, auth.currentUser) { params, user ->
            if (AccessPolicy.has(user, Permission.MANAGE_PARAMETERS))
                params
            else SimulatedParameters()
        }

    override suspend fun createTestUser(
        username: String,
        role: Role
    ): Result<User> = runCatching {
        requireAdmin()

        val user = api.createUser(
            auth.authorization(),
            CreateUserRequest(
                username,
                username,
                "demo123",
                role.name
            )
        ).toDomain()

        revision.update { it + 1 }
        user
    }

    override suspend fun updateRole(
        userId: String,
        role: Role
    ): Result<Unit> = runCatching {
        requireAdmin()

        api.updateRole(
            auth.authorization(),
            userId,
            RoleRequest(role.name)
        )

        revision.update { it + 1 }
    }

    override suspend fun setActive(
        userId: String,
        active: Boolean
    ): Result<Unit> = runCatching {
        requireAdmin()

        api.updateActive(
            auth.authorization(),
            userId,
            ActiveRequest(active)
        )

        revision.update { it + 1 }
    }

    override suspend fun updateParameters(
        parameters: SimulatedParameters
    ): Result<Unit> = runCatching {
        require(
            AccessPolicy.has(
                auth.currentUser.value,
                Permission.MANAGE_PARAMETERS
            )
        )

        require(parameters.maxActivePerResolver in 1..20)

        this.parameters.value = parameters
    }

    private fun requireAdmin() {
        require(
            AccessPolicy.has(
                auth.currentUser.value,
                Permission.MANAGE_USERS
            )
        ) { "No tienes permisos de administrador" }
    }
}
