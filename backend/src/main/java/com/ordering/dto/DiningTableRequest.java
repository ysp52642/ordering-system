package com.ordering.dto;

import com.ordering.model.TableStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DiningTableRequest(
        @NotBlank(message = "桌號代碼不可為空")
        @Size(max = 30, message = "桌號代碼不可超過 30 字")
        String tableCode,
        @NotBlank(message = "餐桌名稱不可為空")
        @Size(max = 100, message = "餐桌名稱不可超過 100 字")
        String tableName,
        @Min(value = 1, message = "容納人數至少需為 1")
        int capacity,
        TableStatus status
) {
}
