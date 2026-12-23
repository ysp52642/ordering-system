package com.ordering.model;

import java.time.OffsetDateTime;

public record MenuCategory(
        Long id,
        String name,
        int sortOrder,
        boolean active,
        OffsetDateTime createdAt
) {
}
