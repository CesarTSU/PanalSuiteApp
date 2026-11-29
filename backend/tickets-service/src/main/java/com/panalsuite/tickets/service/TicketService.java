
package com.panalsuite.tickets.service;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.panalsuite.tickets.entity.Ticket;
import com.panalsuite.tickets.repository.TicketRepository;

@Service
public class TicketService {

    private final TicketRepository ticketRepository;

    public TicketService(TicketRepository ticketRepository) {
        this.ticketRepository = ticketRepository;
    }

    // Obtener todos los tickets
    public List<Ticket> getAllTickets() {
        return ticketRepository.findAll();
    }

    // Buscar un ticket por su identificador
    public Ticket getTicketById(String id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ticket no encontrado"
                ));
    }

    // Crear un nuevo ticket
    public Ticket createTicket(Ticket ticket) {

        validateTicket(ticket);

        long now = System.currentTimeMillis();

        ticket.setId("T-" + UUID.randomUUID());
        ticket.setCreatedAt(now);
        ticket.setUpdatedAt(now);
        ticket.setStatus(Ticket.TicketStatus.ABIERTO);
        ticket.setAssigneeId(null);
        ticket.setAssigneeName(null);

        if (ticket.getPriority() == null) {
            ticket.setPriority(Ticket.Priority.MEDIA);
        }

        return ticketRepository.save(ticket);
    }

    // Actualizar un ticket existente
    @Transactional
    public Ticket updateTicket(String id, Ticket data) {

        Ticket ticket = getTicketById(id);

        validateTicket(data);

        ticket.setTitle(data.getTitle());
        ticket.setDescription(data.getDescription());
        ticket.setFlowType(data.getFlowType());
        ticket.setCategory(data.getCategory());
        ticket.setReferenceLocation(data.getReferenceLocation());
        ticket.setResolvingTeam(data.getResolvingTeam());
        ticket.setAssigneeId(data.getAssigneeId());
        ticket.setAssigneeName(data.getAssigneeName());

        if (data.getPriority() != null) {
            ticket.setPriority(data.getPriority());
        }

        if (data.getStatus() != null) {
            ticket.setStatus(data.getStatus());
        }

        ticket.setUpdatedAt(System.currentTimeMillis());

        return ticketRepository.save(ticket);
    }

    // Eliminar un ticket
    @Transactional
    public void deleteTicket(String id) {

        Ticket ticket = getTicketById(id);

        ticketRepository.delete(ticket);
    }

    // Validar los datos del ticket
    private void validateTicket(Ticket ticket) {

        if (ticket.getTitle() == null
                || ticket.getTitle().trim().length() < 5
                || ticket.getTitle().trim().length() > 80) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El titulo debe tener entre 5 y 80 caracteres"
            );
        }

        if (ticket.getDescription() == null
                || ticket.getDescription().trim().length() < 10
                || ticket.getDescription().trim().length() > 500) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La descripcion debe tener entre 10 y 500 caracteres"
            );
        }

        ticket.setTitle(ticket.getTitle().trim());
        ticket.setDescription(ticket.getDescription().trim());
    }
}
