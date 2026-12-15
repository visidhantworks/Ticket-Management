package com.sidhant.ticket_management.repository;

import com.sidhant.ticket_management.dto.response.TicketResponse;
import com.sidhant.ticket_management.dto.response.TicketSummaryResponse;
import com.sidhant.ticket_management.entity.Ticket;
import com.sidhant.ticket_management.entity.TicketStatus;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    String TICKET_SUMMARY_QUERY = """
            select new com.sidhant.ticket_management.dto.response.TicketSummaryResponse(
                ticket.id, client.name, ticket.title, ticket.priority, ticket.status
            )
            from Ticket ticket join ticket.bankingClient client
            """;

    @Query("""
            select new com.sidhant.ticket_management.dto.response.TicketResponse(
                ticket.id, client.name, ticket.title, ticket.description,
                ticket.category, ticket.priority, ticket.status, ticket.attachment
            )
            from Ticket ticket join ticket.bankingClient client
            """)
    List<TicketResponse> findAllTicketResponses();

    @Query(TICKET_SUMMARY_QUERY + "order by ticket.id desc")
    Slice<TicketSummaryResponse> findTicketSummaries(Pageable pageable);

    @Query(TICKET_SUMMARY_QUERY + "where ticket.id < :before order by ticket.id desc")
    Slice<TicketSummaryResponse> findTicketSummariesBefore(@Param("before") long before, Pageable pageable);

    @Query("""
            select ticket.status as status, count(ticket) as total
            from Ticket ticket
            group by ticket.status
            """)
    List<StatusCount> countTicketsByStatus();

    interface StatusCount {
        TicketStatus getStatus();
        long getTotal();
    }

    List<Ticket> findByRequestorEmail(String email);

    Optional<Ticket> findByIdAndRequestorEmail(Long id, String email);
    List<Ticket> findBySupportEngineerEmail(String email);
     
    List<Ticket> findByStatus(TicketStatus status);

    List<Ticket> findBySupportEngineerIdAndStatus(
        Long supportEngineerId,
        TicketStatus status
    );
}
