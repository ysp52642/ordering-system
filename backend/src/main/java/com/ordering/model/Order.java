package com.ordering.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record Order(
        Long id,
        String orderNo,
        Long tableId,
        String tableCode,
        OrderStatus status,
        BigDecimal totalAmount,
        String note,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<OrderItem> items
) {
}
