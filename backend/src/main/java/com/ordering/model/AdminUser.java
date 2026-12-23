package com.ordering.model;

import java.time.OffsetDateTime;

public record AdminUser(
        Long id,
        String username,
        String passwordHash,
        String displayName,
        String role,
        String roleName,
        boolean active,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
