package com.ordering.model;

import java.time.OffsetDateTime;
import java.util.List;

public record Role(
        Long id,
        String code,
        String name,
        String description,
        boolean system,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<String> permissionCodes
) {
}
