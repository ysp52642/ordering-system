package com.ordering.dto;

import com.ordering.model.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateOrderStatusRequest(
        @NotNull(message = "訂單狀態不可為空")
        OrderStatus status
) {
}
