package com.sidhant.ticket_management.repository;

import com.sidhant.ticket_management.dto.response.SupportEngineerResponse;
import com.sidhant.ticket_management.dto.response.SupportPerformanceResponse;
import com.sidhant.ticket_management.entity.Role;
import com.sidhant.ticket_management.entity.TicketStatus;
import com.sidhant.ticket_management.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    long countByRole(Role role);

    @Query("""
            select new com.sidhant.ticket_management.dto.response.SupportEngineerResponse(
                engineer.id, engineer.name, engineer.email, engineer.role
            )
            from User engineer
            where engineer.role = :role
            """)
    List<SupportEngineerResponse> findEngineersByRole(@Param("role") Role role);

    @Query("""
            select new com.sidhant.ticket_management.dto.response.SupportPerformanceResponse(
                engineer.id, engineer.name,
                sum(case when ticket.status = :pendingStatus then 1L else 0L end),
                sum(case when ticket.status in :attendedStatuses then 1L else 0L end)
            )
            from User engineer
            left join Ticket ticket on ticket.supportEngineer = engineer
            where engineer.role = :role
            group by engineer.id, engineer.name
            """)
    List<SupportPerformanceResponse> findSupportPerformance(
            @Param("role") Role role,
            @Param("pendingStatus") TicketStatus pendingStatus,
            @Param("attendedStatuses") Collection<TicketStatus> attendedStatuses);
}
