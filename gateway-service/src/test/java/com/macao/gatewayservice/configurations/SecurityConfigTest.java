package com.macao.gatewayservice.configurations;

import static org.assertj.core.api.Assertions.assertThat;

import com.macao.gatewayservice.support.GatewayTestBase;
import com.macao.gatewayservice.support.TestTokens;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class SecurityConfigTest extends GatewayTestBase {

    @Test
    void requestWithoutTokenIsRejected() {
        client.get().uri("/api/echo/x").exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void validTokenIsAccepted() {
        client.get().uri("/api/echo/x").headers(h -> h.setBearerAuth(TestTokens.valid())).exchange()
                .expectStatus().isOk();
    }

    @Test
    void expiredTokenIsRejected() {
        client.get().uri("/api/echo/x").headers(h -> h.setBearerAuth(TestTokens.expired())).exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void tokenFromAnotherIssuerIsRejected() {
        client.get().uri("/api/echo/x").headers(h -> h.setBearerAuth(TestTokens.fromIssuer("someone-else"))).exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void tokenWithForgedSignatureIsRejected() {
        client.get().uri("/api/echo/x").headers(h -> h.setBearerAuth(TestTokens.signedWithForgedKey())).exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void malformedTokenIsRejected() {
        client.get().uri("/api/echo/x").headers(h -> h.setBearerAuth("not-a-jwt")).exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void authRoutesArePublic() {
        client.post().uri("/api/auth/login").exchange()
                .expectStatus().isOk();
    }

    @Test
    void queryTokenIsRejectedOutsideWebSocketPaths() {
        client.get().uri("/api/echo/x?access_token={token}", TestTokens.valid()).exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void webSocketPathWithoutTokenIsRejected() {
        client.get().uri("/ws/game/room-1").exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void queryTokenIsAcceptedOnWebSocketPaths() {
        // Security lets it through; there is no game-service here, so routing itself fails afterwards
        client.get().uri("/ws/game/room-1?access_token={token}", TestTokens.valid()).exchange()
                .expectStatus().value(status -> assertThat(status)
                        .isNotEqualTo(HttpStatus.UNAUTHORIZED.value())
                        .isNotEqualTo(HttpStatus.FORBIDDEN.value()));
    }

    @Test
    void healthIsPublic() {
        client.get().uri("/actuator/health").exchange()
                .expectStatus().isOk();
    }

    @Test
    void actuatorInternalsAreDeniedEvenWithAValidToken() {
        client.get().uri("/actuator/gateway/routes").headers(h -> h.setBearerAuth(TestTokens.valid())).exchange()
                .expectStatus().isForbidden();
    }
}
