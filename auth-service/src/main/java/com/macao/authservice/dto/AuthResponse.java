package com.macao.authservice.dto;

public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserInfo user) {

    public record UserInfo(Long id, String username) {
    }

    public static AuthResponse bearer(String token, long expiresIn, Long id, String username) {
        return new AuthResponse(token, "Bearer", expiresIn, new UserInfo(id, username));
    }
}
