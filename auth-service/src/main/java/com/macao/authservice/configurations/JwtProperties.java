package com.macao.authservice.configurations;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties("auth.jwt")
public record JwtProperties( @NotBlank String issuer,
                             @NotNull Duration expiration,
                             @NotBlank String privateKey) {
}
