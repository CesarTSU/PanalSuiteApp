
package com.panalsuite.tickets.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.panalsuite.tickets.entity.Ticket;

@Repository
public interface TicketRepository extends JpaRepository<Ticket, String> {

}
