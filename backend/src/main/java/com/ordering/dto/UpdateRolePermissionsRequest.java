package com.ordering.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record UpdateRolePermissionsRequest(
        @NotNull(message = "權限清單不可為空")
        List<String> permissionCodes
) {
}
