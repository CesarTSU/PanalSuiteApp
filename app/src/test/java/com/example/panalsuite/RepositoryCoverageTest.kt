package com.example.panalsuite

import com.example.panalsuite.data.fake.FakeTicketDataSource
import com.example.panalsuite.data.fake.FakeUserDataSource
import com.example.panalsuite.data.remote.*
import com.example.panalsuite.data.repository.*
import com.example.panalsuite.domain.model.*
import com.example.panalsuite.fakes.FakeTicketDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.Credentials
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class RepositoryCoverageTest {
    private class UsersApi : UserApiService {
        val users = mutableListOf(
            UserDto("U-01", "solicitante", "Usuario 01", "SOLICITANTE"),
            UserDto("U-05", "administrador", "Usuario 05", "ADMINISTRADOR")
        )
        var failure: Exception? = null
        private fun checkFailure() { failure?.let { throw it } }
        override suspend fun login(auth: String): UserDto {
            checkFailure()
            return users.firstOrNull { it.active && auth == Credentials.basic(it.username, "demo123") }
                ?: throw HttpException(Response.error<UserDto>(401, "".toResponseBody()))
        }
        override suspend fun getUsers(auth: String): List<UserDto> {
            checkFailure()
            return users.toList()
        }
        override suspend fun createUser(auth: String, request: CreateUserRequest): UserDto {
            checkFailure()
            check(request.password == "demo123")
            return UserDto("U-new", request.username, request.displayName, request.role).also { users.add(it) }
        }
        override suspend fun updateRole(auth: String, id: String, request: RoleRequest): UserDto {
            checkFailure()
            val index = users.indexOfFirst { it.id == id }
            return users[index].copy(role = request.role).also { users[index] = it }
        }
        override suspend fun updateActive(auth: String, id: String, request: ActiveRequest): UserDto {
            checkFailure()
            val index = users.indexOfFirst { it.id == id }
            return users[index].copy(active = request.active).also { users[index] = it }
        }
    }

    private class TicketsApi : TicketApiService {
        val tickets = mutableListOf<TicketDto>()
        var failure: Exception? = null
        private fun checkFailure() { failure?.let { throw it } }
        override suspend fun getTickets(auth: String): List<TicketDto> {
            checkFailure()
            return tickets.toList()
        }
        override suspend fun createTicket(auth: String, ticket: TicketDto): TicketDto {
            checkFailure()
            return ticket.copy(id = "T-server-${tickets.size + 1}", status = "ABIERTO").also { tickets.add(it) }
        }
        override suspend fun updateTicket(auth: String, id: String, ticket: TicketDto): TicketDto {
            checkFailure()
            val index = tickets.indexOfFirst { it.id == id }
            return ticket.copy(id = id).also { tickets[index] = it }
        }
        override suspend fun deleteTicket(auth: String, id: String) {
            checkFailure()
            tickets.removeAll { it.id == id }
        }
    }

    @Test fun remoteLoginAndLogout() = runTest {
        val auth = RemoteAuthRepository(UsersApi())
        assertNull(auth.currentUser.value)
        assertTrue(runCatching { auth.authorization() }.isFailure)
        val user = auth.login(" SOLICITANTE ", "demo123").getOrThrow()
        assertEquals("U-01", user.id)
        assertEquals(user, auth.currentUser.value)
        assertEquals(Credentials.basic("solicitante", "demo123"), auth.authorization())
        assertTrue(auth.login("solicitante", "incorrecta").isFailure)
        assertNull(auth.currentUser.value)
        auth.login("administrador", "demo123").getOrThrow()
        auth.logout()
        assertNull(auth.currentUser.value)
        assertTrue(runCatching { auth.authorization() }.isFailure)
    }

    @Test fun remoteLoginErrorsAndCancellation() = runTest {
        val api = UsersApi()
        val auth = RemoteAuthRepository(api)
        api.failure = HttpException(Response.error<UserDto>(503, "".toResponseBody()))
        assertEquals("Error del servidor: 503", auth.login("solicitante", "demo123").exceptionOrNull()?.message)
        api.failure = IOException("offline")
        assertEquals("No se pudo conectar con el servidor", auth.login("solicitante", "demo123").exceptionOrNull()?.message)
        api.failure = CancellationException("cancelada")
        try {
            auth.login("solicitante", "demo123")
            fail("Debe propagar la cancelacion")
        } catch (_: CancellationException) { assertNull(auth.currentUser.value) }
    }

    @Test fun remoteAdministrationAndPermissions() = runTest {
        val api = UsersApi()
        val auth = RemoteAuthRepository(api)
        val admin = RemoteUserAdminRepository(api, auth)
        assertTrue(admin.observeUsers().first().isEmpty())
        assertEquals(SimulatedParameters(), admin.observeParameters().first())
        auth.login("solicitante", "demo123").getOrThrow()
        assertTrue(admin.createTestUser("nuevo", Role.RESOLUTOR).isFailure)
        assertTrue(admin.updateRole("U-01", Role.RESOLUTOR).isFailure)
        assertTrue(admin.setActive("U-01", false).isFailure)
        assertTrue(admin.updateParameters(SimulatedParameters(6)).isFailure)
        auth.login("administrador", "demo123").getOrThrow()
        assertEquals(2, admin.observeUsers().first().size)
        val newUser = admin.createTestUser("nuevo", Role.RESOLUTOR).getOrThrow()
        assertEquals(Role.RESOLUTOR, newUser.role)
        admin.updateRole(newUser.id, Role.SUPERVISOR).getOrThrow()
        admin.setActive(newUser.id, false).getOrThrow()
        val stored = admin.observeUsers().first().first { it.id == newUser.id }
        assertEquals(Role.SUPERVISOR, stored.role)
        assertFalse(stored.active)
        val params = SimulatedParameters(8, false)
        admin.updateParameters(params).getOrThrow()
        assertEquals(params, admin.observeParameters().first())
        assertTrue(admin.updateParameters(SimulatedParameters(0)).isFailure)
        api.failure = IOException("offline")
        assertTrue(admin.observeUsers().first().isEmpty())
        assertTrue(admin.createTestUser("otro", Role.RESOLUTOR).isFailure)
        assertTrue(admin.updateRole(newUser.id, Role.RESOLUTOR).isFailure)
        assertTrue(admin.setActive(newUser.id, true).isFailure)
    }

    @Test fun remoteTicketsCrudAndRoomCache() = runTest {
        val api = TicketsApi()
        val dao = FakeTicketDao()
        val auth = AuthRepositoryImpl(FakeUserDataSource())
        val repo = TicketRepositoryImpl(dao, FakeTicketDataSource(), auth, api)
        auth.login("solicitante", "demo123").getOrThrow()
        repo.refresh().getOrThrow()
        assertTrue(repo.observeTickets().first().isEmpty())
        val created = repo.createTicket("Falla de impresora", "La impresora no responde al imprimir.", Priority.ALTA, "", "", "", "").getOrThrow()
        assertEquals("T-server-1", created.id)
        assertEquals(SyncState.SYNCED, created.syncState)
        assertEquals("U-01", created.creatorId)
        assertEquals("Soporte TI", created.flowType)
        assertEquals(created.id, repo.observeTickets().first().single().id)
        assertEquals(1, api.tickets.size)
        assertTrue(repo.observeHistory(created.id).first().isNotEmpty())
        auth.login("solicitante2", "demo123").getOrThrow()
        assertTrue(repo.deleteTicket(created.id).isFailure)
        assertNull(repo.observeTicket(created.id).first())
        auth.login("resolutor", "demo123").getOrThrow()
        repo.updateStatus(created.id, TicketStatus.EN_PROGRESO).getOrThrow()
        assertEquals("EN_PROGRESO", api.tickets.single().status)
        assertEquals("U-02", api.tickets.single().assigneeId)
        assertEquals(TicketStatus.EN_PROGRESO, repo.observeTicket(created.id).first()?.status)
        repo.updateStatus(created.id, TicketStatus.EN_REVISION).getOrThrow()
        repo.updateStatus(created.id, TicketStatus.RESUELTO).getOrThrow()
        auth.login("solicitante", "demo123").getOrThrow()
        repo.updateStatus(created.id, TicketStatus.ABIERTO).getOrThrow()
        assertNull(api.tickets.single().assigneeId)
        repo.deleteTicket(created.id).getOrThrow()
        assertTrue(api.tickets.isEmpty())
        assertNull(dao.getById(created.id))
        assertTrue(repo.observeTickets().first().isEmpty())
    }

    @Test fun remoteTicketsFailuresDoNotCreateOrDeleteCache() = runTest {
        val api = TicketsApi()
        val dao = FakeTicketDao()
        val auth = AuthRepositoryImpl(FakeUserDataSource())
        val repo = TicketRepositoryImpl(dao, FakeTicketDataSource(), auth, api)
        auth.login("solicitante", "demo123").getOrThrow()
        assertTrue(repo.createTicket("x", "Descripcion suficientemente larga", Priority.MEDIA).isFailure)
        assertTrue(repo.createTicket("Titulo valido", "x", Priority.MEDIA).isFailure)
        api.failure = IOException("offline")
        assertTrue(repo.refresh().isFailure)
        assertTrue(repo.createTicket("Titulo valido", "Descripcion suficientemente larga", Priority.MEDIA).isFailure)
        assertEquals(0, dao.count())
        api.failure = null
        val ticket = repo.createTicket("Titulo valido", "Descripcion suficientemente larga", Priority.MEDIA).getOrThrow()
        api.failure = IOException("offline")
        assertTrue(repo.deleteTicket(ticket.id).isFailure)
        assertNotNull(dao.getById(ticket.id))
        auth.login("resolutor", "demo123").getOrThrow()
        assertTrue(repo.updateStatus(ticket.id, TicketStatus.EN_PROGRESO).isFailure)
        assertEquals(TicketStatus.ABIERTO, repo.observeTicket(ticket.id).first()?.status)
        api.failure = CancellationException("cancelada")
        try { repo.refresh(); fail("Debe propagar cancelacion") } catch (_: CancellationException) { }
    }

    @Test fun localTicketValidationAndDeletion() = runTest {
        val auth = AuthRepositoryImpl(FakeUserDataSource())
        val repo = TicketRepositoryImpl(FakeTicketDao(), FakeTicketDataSource(), auth)
        assertTrue(repo.deleteTicket("missing").isFailure)
        assertTrue(repo.addComment("missing", "texto").isFailure)
        assertTrue(repo.addEvidence("missing", "foto.png").isFailure)
        assertEquals(TicketSummary(), repo.observeSummary().first())
        assertTrue(repo.observeComments("missing").first().isEmpty())
        assertTrue(repo.observeEvidence("missing").first().isEmpty())
        assertTrue(repo.observeHistory("missing").first().isEmpty())
        auth.login("solicitante", "demo123").getOrThrow()
        repo.refresh().getOrThrow()
        repo.refresh().getOrThrow()
        assertTrue(repo.deleteTicket("missing").isFailure)
        val ticket = repo.createTicket("Titulo valido", "Descripcion suficientemente larga", Priority.MEDIA).getOrThrow()
        assertTrue(repo.addComment(ticket.id, " ").isFailure)
        assertTrue(repo.addComment(ticket.id, "x".repeat(501)).isFailure)
        repo.deleteTicket(ticket.id).getOrThrow()
        assertNull(repo.observeTicket(ticket.id).first())
        auth.login("resolutor", "demo123").getOrThrow()
        repo.updateStatus("T-001", TicketStatus.EN_PROGRESO).getOrThrow()
        assertTrue(repo.addEvidence("T-001", " ").isFailure)
        assertTrue(repo.addEvidence("T-001", "x".repeat(101)).isFailure)
    }

    @Test fun localAdministrationValidation() = runTest {
        val users = FakeUserDataSource()
        val auth = AuthRepositoryImpl(users)
        val admin = UserAdminRepositoryImpl(users, auth)
        assertEquals(SimulatedParameters(), admin.observeParameters().first())
        assertTrue(admin.updateRole("U-01", Role.RESOLUTOR).isFailure)
        assertTrue(admin.setActive("U-01", false).isFailure)
        assertTrue(admin.updateParameters(SimulatedParameters(6)).isFailure)
        auth.login("administrador", "demo123").getOrThrow()
        assertTrue(admin.observeUsers().first().isNotEmpty())
        assertTrue(admin.createTestUser("a!", Role.RESOLUTOR).isFailure)
        assertTrue(admin.createTestUser("solicitante", Role.RESOLUTOR).isFailure)
        assertTrue(admin.updateRole("missing", Role.RESOLUTOR).isFailure)
        assertTrue(admin.setActive("missing", false).isFailure)
        assertTrue(admin.updateParameters(SimulatedParameters(21)).isFailure)
        val params = SimulatedParameters(7, false)
        admin.updateParameters(params).getOrThrow()
        assertEquals(params, admin.observeParameters().first())
    }
}
