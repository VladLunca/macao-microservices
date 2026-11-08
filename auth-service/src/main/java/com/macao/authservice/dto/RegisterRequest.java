package com.macao.authservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        // No '@' allowed, so a login value containing '@' is always an email
        @NotBlank
        @Pattern(regexp = "^[a-zA-Z0-9_]{3,20}$",
                message = "must be 3-20 characters: letters, digits or underscore")
        String username,

        @NotBlank @Email @Size(max = 255)
        String email,

        // BCrypt only uses the first 72 bytes
        @NotBlank @Size(min = 8, max = 72)
        String password) {
}
