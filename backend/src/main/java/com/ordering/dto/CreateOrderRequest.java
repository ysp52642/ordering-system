package com.ordering.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateOrderRequest(
        @NotBlank(message = "桌號不可為空")
        String tableCode,
        @Size(max = 500, message = "訂單備註不可超過 500 字")
        String note,
        @NotEmpty(message = "訂單至少需包含一道餐點")
        @Valid
        List<CreateOrderItemRequest> items
) {
}
