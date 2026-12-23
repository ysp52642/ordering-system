package com.ordering.dto;

import jakarta.validation.constraints.NotBlank;

public record SelectedOptionRequest(
        @NotBlank(message = "規格群組代碼不可為空")
        String groupId,
        @NotBlank(message = "選項代碼不可為空")
        String choiceId
) {
}
