package com.ordering.dto;

import java.util.List;

public record AdminProfileResponse(
        Long id,
        String username,
        String displayName,
        String role,
        String roleName,
        List<String> permissions
) {
}
