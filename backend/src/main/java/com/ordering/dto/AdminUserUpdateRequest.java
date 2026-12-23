package com.ordering.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminUserUpdateRequest(
        @NotBlank(message = "顯示名稱不可為空")
        @Size(max = 100, message = "顯示名稱不可超過 100 字")
        String displayName,
        @NotBlank(message = "角色代碼不可為空")
        String role,
        Boolean active,
        @Size(min = 6, max = 100, message = "新密碼長度至少需 6 碼")
        String newPassword
) {
}
