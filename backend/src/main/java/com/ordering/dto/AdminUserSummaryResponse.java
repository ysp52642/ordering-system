package com.ordering.dto;

import java.time.OffsetDateTime;

public record AdminUserSummaryResponse(
        Long id,
        String username,
        String displayName,
        String role,
        String roleName,
        boolean active,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
