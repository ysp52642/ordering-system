package com.ordering.dto;

import jakarta.validation.constraints.NotNull;

public record ToggleUserStatusRequest(
        @NotNull(message = "啟用狀態不可為空")
        Boolean active
) {
}
