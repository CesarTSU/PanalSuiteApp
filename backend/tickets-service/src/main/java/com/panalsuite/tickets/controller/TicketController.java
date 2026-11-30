package com.panalsuite.tickets.controller;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import com.panalsuite.tickets.entity.Ticket;
import com.panalsuite.tickets.entity.Ticket.TicketStatus;
import com.panalsuite.tickets.service.TicketService;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {
    private final TicketService ticketService;
    private final RestClient usersClient;

    public TicketController(TicketService ticketService,
            @Value("${panal.users.url:http://localhost:8082}") String usersUrl) {
        this.ticketService = ticketService;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.usersClient = RestClient.builder().baseUrl(usersUrl)
                .requestFactory(factory).build();
    }

    public record UserSession(String id, String username, String displayName,
                              String role, boolean active) {}

    private UserSession authenticate(String auth) {
        if (auth == null || !auth.regionMatches(true, 0, "Basic ", 0, 6)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Autenticacion requerida");
        }
        UserSession user;
        try {
            user = usersClient.get().uri("/api/users/me")
                    .header(HttpHeaders.AUTHORIZATION, auth)
                    .retrieve().body(UserSession.class);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 401 || e.getStatusCode().value() == 403) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales invalidas");
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Servicio de usuarios no disponible");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Servicio de usuarios no disponible");
        }
        if (user == null || !user.active() || user.id() == null || user.role() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesion invalida");
        }
        return user;
    }

    private void require(boolean allowed) {
        if (!allowed) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Operacion no permitida");
    }

    private boolean canView(UserSession user, Ticket ticket) {
        return switch (user.role()) {
            case "SUPERVISOR" -> true;
            case "SOLICITANTE" -> user.id().equals(ticket.getCreatorId());
            case "RESOLUTOR" -> ticket.getAssigneeId() == null || user.id().equals(ticket.getAssigneeId());
            default -> false;
        };
    }

    private boolean canTransition(UserSession user, Ticket ticket, TicketStatus target) {
        if (target == null || !canView(user, ticket)) return false;
        var from = ticket.getStatus();
        boolean mine = user.id().equals(ticket.getAssigneeId());
        return switch (user.role()) {
            case "SOLICITANTE" -> from == TicketStatus.RESUELTO
                    && (target == TicketStatus.CERRADO || target == TicketStatus.ABIERTO);
            case "RESOLUTOR" ->
                    (from == TicketStatus.ABIERTO && target == TicketStatus.EN_PROGRESO
                        && (ticket.getAssigneeId() == null || mine))
                    || (mine && from == TicketStatus.EN_PROGRESO && target == TicketStatus.EN_REVISION)
                    || (mine && from == TicketStatus.EN_REVISION
                        && (target == TicketStatus.EN_PROGRESO || target == TicketStatus.RESUELTO));
            default -> false;
        };
    }

    @GetMapping
    public List<Ticket> getAllTickets(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        var user = authenticate(auth);
        var tickets = ticketService.getAllTickets();
        // Estos perfiles solo necesitan los estados para calcular indicadores en Android.
        if ("GERENCIA".equals(user.role()) || "ADMINISTRADOR".equals(user.role())) {
            List<Ticket> indicators = new ArrayList<>();
            for (Ticket ticket : tickets) {
                Ticket item = new Ticket();
                item.setId("IND-" + indicators.size());
                item.setTitle("Indicador");
                item.setDescription("Registro de indicador");
                item.setStatus(ticket.getStatus());
                item.setAssigneeId("INDICADOR");
                indicators.add(item);
            }
            return indicators;
        }
        require(List.of("SOLICITANTE", "RESOLUTOR", "SUPERVISOR").contains(user.role()));
        return tickets.stream().filter(t -> canView(user, t)).toList();
    }

    @GetMapping("/{id}")
    public Ticket getTicketById(@PathVariable String id,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        var user = authenticate(auth);
        var ticket = ticketService.getTicketById(id);
        require(canView(user, ticket));
        return ticket;
    }

    @PostMapping
    public ResponseEntity<Ticket> createTicket(@RequestBody Ticket ticket,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        var user = authenticate(auth);
        require("SOLICITANTE".equals(user.role()));
        ticket.setCreatorId(user.id());
        ticket.setCreatorName(user.displayName());
        return ResponseEntity.status(HttpStatus.CREATED).body(ticketService.createTicket(ticket));
    }

    @PutMapping("/{id}")
    public synchronized Ticket updateTicket(@PathVariable String id, @RequestBody Ticket data,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        var user = authenticate(auth);
        var ticket = ticketService.getTicketById(id);
        var target = data.getStatus();
        require(canTransition(user, ticket, target));
        if (ticket.getStatus() == TicketStatus.ABIERTO && target == TicketStatus.EN_PROGRESO) {
            ticket.setAssigneeId(user.id());
            ticket.setAssigneeName(user.displayName());
        } else if (target == TicketStatus.ABIERTO) {
            ticket.setAssigneeId(null);
            ticket.setAssigneeName(null);
        }
        // No aceptar cambios de identidad, prioridad, titulo o asignacion desde el cliente.
        ticket.setStatus(target);
        return ticketService.updateTicket(id, ticket);
    }

    @DeleteMapping("/{id}")
    public synchronized ResponseEntity<Void> deleteTicket(@PathVariable String id,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        var user = authenticate(auth);
        var ticket = ticketService.getTicketById(id);
        require("SOLICITANTE".equals(user.role()) && user.id().equals(ticket.getCreatorId())
                && ticket.getStatus() == TicketStatus.ABIERTO && ticket.getAssigneeId() == null);
        ticketService.deleteTicket(id);
        return ResponseEntity.noContent().build();
    }
}
