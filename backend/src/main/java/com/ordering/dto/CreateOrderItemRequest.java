package com.ordering.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateOrderItemRequest(
        @NotNull(message = "餐點 ID 不可為空")
        Long menuItemId,
        @Min(value = 1, message = "數量至少需為 1")
        int quantity,
        @Valid
        List<SelectedOptionRequest> selectedOptions,
        @Size(max = 255, message = "單品備註不可超過 255 字")
        String itemNote
) {
}
