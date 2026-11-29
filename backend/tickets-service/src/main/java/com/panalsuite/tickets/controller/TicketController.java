
package com.panalsuite.tickets.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.panalsuite.tickets.entity.Ticket;
import com.panalsuite.tickets.service.TicketService;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    // Obtener todos los tickets
    @GetMapping
    public List<Ticket> getAllTickets() {
        return ticketService.getAllTickets();
    }

    // Obtener un ticket por ID
    @GetMapping("/{id}")
    public Ticket getTicketById(@PathVariable String id) {
        return ticketService.getTicketById(id);
    }

    // Crear un ticket
    @PostMapping
    public ResponseEntity<Ticket> createTicket(
            @RequestBody Ticket ticket) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ticketService.createTicket(ticket));
    }

    // Actualizar un ticket
    @PutMapping("/{id}")
    public Ticket updateTicket(
            @PathVariable String id,
            @RequestBody Ticket ticket) {

        return ticketService.updateTicket(id, ticket);
    }

    // Eliminar un ticket
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTicket(
            @PathVariable String id) {

        ticketService.deleteTicket(id);

        return ResponseEntity.noContent().build();
    }
}
