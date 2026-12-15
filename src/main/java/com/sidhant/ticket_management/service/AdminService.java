package com.sidhant.ticket_management.service;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sidhant.ticket_management.dto.response.AdminDashboardResponse;
import com.sidhant.ticket_management.dto.response.AdminTicketPageResponse;
import com.sidhant.ticket_management.dto.response.SupportEngineerResponse;
import com.sidhant.ticket_management.dto.response.SupportPerformanceResponse;
import com.sidhant.ticket_management.dto.response.TicketResponse;
import com.sidhant.ticket_management.entity.Role;
import com.sidhant.ticket_management.entity.TicketStatus;
import com.sidhant.ticket_management.entity.User;
import com.sidhant.ticket_management.exception.UserAlreadyExistsException;
import com.sidhant.ticket_management.repository.TicketRepository;
import com.sidhant.ticket_management.repository.UserRepository;
@Service
public class AdminService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TicketRepository ticketRepository;
    public AdminService(UserRepository userRepository , PasswordEncoder passwordEncoder, TicketRepository ticketRepository){
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.ticketRepository = ticketRepository;
    }
    public void createRequestor(String name, String email, String password) {
        createUser(name, email, password, Role.REQUESTOR);
    }

    public void createSupportEngineer(String name, String email, String password) {
        createUser(name, email, password, Role.SUPPORT_ENGINEER);
    }

    private void createUser(String name, String email, String password, Role role) {
        if (userRepository.findByEmail(email).isPresent()) {
            throw new UserAlreadyExistsException("User with this Email is already Present!!");
        }
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(role);
        userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboard() {
        long totalTickets = 0;
        long openTickets = 0;
        long inProgressTickets = 0;
        for (var count : ticketRepository.countTicketsByStatus()) {
            totalTickets += count.getTotal();
            if (count.getStatus() == TicketStatus.OPEN) {
                openTickets = count.getTotal();
            } else if (count.getStatus() == TicketStatus.IN_PROGRESS) {
                inProgressTickets = count.getTotal();
            }
        }

        return new AdminDashboardResponse(
                totalTickets,
                openTickets,
                inProgressTickets,
                userRepository.countByRole(Role.SUPPORT_ENGINEER),
                ticketRepository.findTicketSummaries(PageRequest.ofSize(10)).getContent()
        );
    }

    public AdminTicketPageResponse getTicketPage(Long before, int size) {
        var pageRequest = PageRequest.ofSize(size);
        var page = before == null
                ? ticketRepository.findTicketSummaries(pageRequest)
                : ticketRepository.findTicketSummariesBefore(before, pageRequest);
        var tickets = page.getContent();
        Long nextBefore = page.hasNext() ? tickets.getLast().id() : null;
        return new AdminTicketPageResponse(tickets, nextBefore);
    }

    public List<SupportPerformanceResponse> getSupportPerformance() {
        return userRepository.findSupportPerformance(
                Role.SUPPORT_ENGINEER,
                TicketStatus.OPEN,
                List.of(TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED, TicketStatus.CLOSED)
        );
    }
public List<TicketResponse> getSolvedTickets(Long supportEngineerId) {

    return ticketRepository
            .findBySupportEngineerIdAndStatus(
                    supportEngineerId,
                    TicketStatus.RESOLVED
            )
            .stream()
            .map(ticket -> new TicketResponse(
                    ticket.getId(),
                    ticket.getBankingClient().getName(),
                    ticket.getTitle(),
                    ticket.getDescription(),
                    ticket.getCategory(),
                    ticket.getPriority(),
                    ticket.getStatus(),
                    ticket.getAttachment()
            ))
            .toList();
}
    public List<SupportEngineerResponse> getSupportEngineers() {
        return userRepository.findEngineersByRole(Role.SUPPORT_ENGINEER);
    }

}
