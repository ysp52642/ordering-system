package com.ordering.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record OptionChoice(
        @NotBlank(message = "選項代碼不可為空")
        String choiceId,
        @NotBlank(message = "選項名稱不可為空")
        String name,
        @NotNull(message = "加價金額不可為空")
        @DecimalMin(value = "0.00", message = "加價金額不可小於 0")
        BigDecimal priceDelta
) {
}
