package com.ordering.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AdminUserCreateRequest(
        @NotBlank(message = "帳號不可為空")
        @Size(min = 3, max = 50, message = "帳號長度需介於 3 到 50 字之間")
        @Pattern(regexp = "^[a-zA-Z0-9_.-]+$", message = "帳號僅限英數字與 _ . -")
        String username,
        @NotBlank(message = "密碼不可為空")
        @Size(min = 6, max = 100, message = "密碼長度至少需 6 碼")
        String password,
        @NotBlank(message = "顯示名稱不可為空")
        @Size(max = 100, message = "顯示名稱不可超過 100 字")
        String displayName,
        @NotBlank(message = "角色代碼不可為空")
        String role,
        Boolean active
) {
}
