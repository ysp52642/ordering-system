package com.ordering.dto;

import jakarta.validation.constraints.NotNull;

public record ToggleAvailabilityRequest(
        @NotNull(message = "上架狀態不可為空")
        Boolean available
) {
}
