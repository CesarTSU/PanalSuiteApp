
package com.example.panalsuite.data.repository

import com.example.panalsuite.data.remote.UserApiService
import com.example.panalsuite.domain.model.User
import com.example.panalsuite.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.Credentials
import retrofit2.HttpException

class RemoteAuthRepository(
    private val api: UserApiService
) : AuthRepository {

    private val _currentUser = MutableStateFlow<User?>(null)

    override val currentUser: StateFlow<User?> = _currentUser

    private var credentials: String? = null

    override suspend fun login(
        username: String,
        password: String
    ): Result<User> {

        logout()

        return try {
            val header = Credentials.basic(
                username.trim().lowercase(),
                password
            )

            val user = api.login(header).toDomain()

            credentials = header
            _currentUser.value = user

            Result.success(user)

        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            Result.failure(
                IllegalArgumentException(
                    if (e.code() == 401)
                        "Credenciales incorrectas"
                    else "Error del servidor: ${e.code()}"
                )
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "No se pudo conectar con el servidor"
                )
            )
        }
    }

    fun authorization(): String =
        credentials ?: error("No hay una sesion activa")

    override fun logout() {
        credentials = null
        _currentUser.value = null
    }
}
