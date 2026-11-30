package com.example.panalsuite.data.remote

import com.example.panalsuite.domain.model.Priority
import com.example.panalsuite.domain.model.SyncState
import com.example.panalsuite.domain.model.Ticket
import com.example.panalsuite.domain.model.TicketStatus
import kotlinx.serialization.Serializable
import retrofit2.http.*

@Serializable
data class TicketDto(
    val id: String,
    val title: String,
    val description: String,
    val status: String? = null,
    val priority: String? = null,
    val flowType: String? = null,
    val category: String? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val referenceLocation: String? = null,
    val creatorId: String? = null,
    val creatorName: String? = null,
    val resolvingTeam: String? = null,
    val assigneeId: String? = null,
    val assigneeName: String? = null,
)

fun TicketDto.toDomain() = Ticket(
    id = id,
    title = title,
    description = description,
    status = TicketStatus.valueOf(status ?: "ABIERTO"),
    priority = Priority.valueOf(priority ?: "MEDIA"),
    flowType = flowType ?: "Soporte TI",
    category = category ?: "General",
    createdAt = createdAt,
    updatedAt = updatedAt,
    referenceLocation = referenceLocation ?: "Sede Central",
    creatorId = creatorId ?: "",
    creatorName = creatorName ?: "Solicitante",
    resolvingTeam = resolvingTeam ?: "Mesa de Ayuda TI",
    assigneeId = assigneeId,
    assigneeName = assigneeName,
    syncState = SyncState.SYNCED,
)

fun Ticket.toDto() = TicketDto(
    id = id, title = title, description = description,
    status = status.name, priority = priority.name,
    flowType = flowType, category = category,
    createdAt = createdAt, updatedAt = updatedAt,
    referenceLocation = referenceLocation, creatorId = creatorId,
    creatorName = creatorName, resolvingTeam = resolvingTeam,
    assigneeId = assigneeId, assigneeName = assigneeName,
)

interface TicketApiService {
    @GET("tickets")
    suspend fun getTickets(@Header("Authorization") auth: String): List<TicketDto>

    @POST("tickets")
    suspend fun createTicket(@Header("Authorization") auth: String, @Body ticket: TicketDto): TicketDto

    @PUT("tickets/{id}")
    suspend fun updateTicket(@Header("Authorization") auth: String, @Path("id") id: String, @Body ticket: TicketDto): TicketDto

    @DELETE("tickets/{id}")
    suspend fun deleteTicket(@Header("Authorization") auth: String, @Path("id") id: String): Unit
}