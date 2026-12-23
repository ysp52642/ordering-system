package com.ordering.model;

public record Permission(
        Long id,
        String code,
        String name,
        String module,
        String description,
        int sortOrder
) {
}
