package com.ordering.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record RoleUpsertRequest(
        @NotBlank(message = "角色代碼不可為空")
        @Size(max = 40, message = "角色代碼不可超過 40 字")
        @Pattern(regexp = "^[A-Z0-9_]+$", message = "角色代碼僅限大寫英文字母、數字與底線")
        String code,
        @NotBlank(message = "角色名稱不可為空")
        @Size(max = 80, message = "角色名稱不可超過 80 字")
        String name,
        @Size(max = 255, message = "角色說明不可超過 255 字")
        String description,
        List<String> permissionCodes
) {
}
