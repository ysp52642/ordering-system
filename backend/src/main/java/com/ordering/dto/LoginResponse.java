package com.ordering.dto;

public record LoginResponse(
        String token,
        String tokenType,
        long expiresInMs,
        AdminProfileResponse user
) {
}
