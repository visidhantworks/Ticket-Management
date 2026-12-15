package com.sidhant.ticket_management.controller;

import com.sidhant.ticket_management.dto.request.AssignTicketRequest;
import com.sidhant.ticket_management.dto.request.CreateUserRequest;
import com.sidhant.ticket_management.dto.response.AdminDashboardResponse;
import com.sidhant.ticket_management.dto.response.AdminTicketPageResponse;
import com.sidhant.ticket_management.dto.response.SupportEngineerResponse;
import com.sidhant.ticket_management.dto.response.SupportPerformanceResponse;
import com.sidhant.ticket_management.dto.response.TicketHistoryResponse;
import com.sidhant.ticket_management.dto.response.TicketResponse;
import com.sidhant.ticket_management.service.AdminService;
import com.sidhant.ticket_management.service.TicketService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final TicketService ticketService;
    private final AdminService adminService;

    public AdminController(
            TicketService ticketService,
            AdminService adminService) {

        this.ticketService = ticketService;
        this.adminService = adminService;
    }

     

    @PostMapping("/tickets/{ticketId}/assign")
    public TicketResponse assignTicket(
            @PathVariable Long ticketId,
            @Valid @RequestBody AssignTicketRequest request) {

        return ticketService.assignTicket(
                ticketId,
                request.getSupportEngineerId()
        );
    }

    @PostMapping("/tickets/{ticketId}/reassign")
    public TicketResponse reassignTicket(
            @PathVariable Long ticketId,
            @Valid @RequestBody AssignTicketRequest request) {

        return ticketService.reassignTicket(
                ticketId,
                request.getSupportEngineerId()
        );
    }
    @PostMapping("/users/requestor")
    @ResponseStatus(HttpStatus.CREATED)
    public void createRequestor(
            @Valid @RequestBody CreateUserRequest request) {
                adminService.createRequestor(
                request.getName(),
                request.getEmail(),
                request.getPassword()
        );
    }
    @PostMapping("/users/support")
    @ResponseStatus(HttpStatus.CREATED)
    public void createSupportEngineer(
            @Valid @RequestBody CreateUserRequest request) {

        adminService.createSupportEngineer(
                request.getName(),
                request.getEmail(),
                request.getPassword()
        );
    }
    @GetMapping("/users/support")
    public List<SupportEngineerResponse> getSupportEngineers() {
        return adminService.getSupportEngineers();
    }

    @GetMapping("/dashboard")
    public AdminDashboardResponse getDashboard() {
        return adminService.getDashboard();
    }

    @GetMapping("/tickets/page")
    public AdminTicketPageResponse getTicketPage(
            @RequestParam(required = false) @Positive Long before,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return adminService.getTicketPage(before, size);
    }

    @GetMapping("/support/performance")
    public List<SupportPerformanceResponse> getSupportPerformance() {

        return adminService.getSupportPerformance();
    }
    @GetMapping("/tickets")
    public List<TicketResponse> getAllTickets() {

        return ticketService.getAllTickets();
    }
    @GetMapping("/tickets/{ticketId}/history")
    public List<TicketHistoryResponse> getTicketHistory(
            @PathVariable Long ticketId) {
        return ticketService.getTicketHistory(ticketId);
    }
        
    @GetMapping("/tickets/{ticketId}")
    public TicketResponse getTicketById(
            @PathVariable Long ticketId) {

        return ticketService.getSupportTicket(ticketId);
    }
    @GetMapping("/support/{supportEngineerId}/solved-tickets")
    public List<TicketResponse> getSolvedTickets(
            @PathVariable Long supportEngineerId) {

        return adminService.getSolvedTickets(supportEngineerId);
    }
}
