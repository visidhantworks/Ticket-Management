package com.sidhant.ticket_management.dto.response;

import java.util.List;

public record AdminDashboardResponse(
        long totalTickets,
        long openTickets,
        long inProgressTickets,
        long supportEngineers,
        List<TicketSummaryResponse> latestTickets) {
}
