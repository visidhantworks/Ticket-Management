package com.sidhant.ticket_management.dto.response;

import java.util.List;

public record AdminTicketPageResponse(List<TicketSummaryResponse> tickets, Long nextBefore) {
}
