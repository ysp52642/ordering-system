package com.ordering.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import java.util.List;

public record OptionGroup(
        @NotBlank(message = "規格群組代碼不可為空")
        String groupId,
        @NotBlank(message = "規格群組名稱不可為空")
        String name,
        @NotBlank(message = "規格類型不可為空")
        @Pattern(regexp = "SINGLE|MULTIPLE", message = "規格類型必須為 SINGLE 或 MULTIPLE")
        String type,
        boolean required,
        @NotEmpty(message = "規格選項至少需有一項")
        @Valid
        List<OptionChoice> choices
) {
}
