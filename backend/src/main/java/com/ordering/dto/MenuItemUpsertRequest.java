package com.ordering.dto;

import com.ordering.model.OptionGroup;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record MenuItemUpsertRequest(
        @NotNull(message = "分類 ID 不可為空")
        Long categoryId,
        @NotBlank(message = "餐點名稱不可為空")
        @Size(max = 120, message = "餐點名稱不可超過 120 字")
        String name,
        String description,
        @NotNull(message = "基本售價不可為空")
        @DecimalMin(value = "0.00", message = "基本售價不可小於 0")
        BigDecimal basePrice,
        @Size(max = 500, message = "圖片網址不可超過 500 字")
        String imageUrl,
        @Valid
        List<OptionGroup> optionsSchema,
        Boolean available,
        Integer sortOrder
) {
}
