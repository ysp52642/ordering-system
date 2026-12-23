package com.ordering.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record MenuItem(
        Long id,
        Long categoryId,
        String categoryName,
        String name,
        String description,
        BigDecimal basePrice,
        String imageUrl,
        List<OptionGroup> optionsSchema,
        boolean available,
        int sortOrder,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
