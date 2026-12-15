package com.sidhant.ticket_management.dto.response;

import com.sidhant.ticket_management.entity.Role;

public record SupportEngineerResponse(Long id, String name, String email, Role role) {
}
