package com.ordering.model;

import java.time.OffsetDateTime;

public record DiningTable(
        Long id,
        String tableCode,
        String tableName,
        int capacity,
        TableStatus status,
        String qrToken,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
