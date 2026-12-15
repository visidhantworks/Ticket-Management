package com.sidhant.ticket_management.dto.response;

import com.sidhant.ticket_management.entity.Priority;
import com.sidhant.ticket_management.entity.TicketStatus;

public record TicketSummaryResponse(
        Long id,
        String bankingClient,
        String title,
        Priority priority,
        TicketStatus status) {
}
