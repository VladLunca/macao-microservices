package com.macao.gatewayservice.filters;

import com.macao.gatewayservice.support.GatewayTestBase;
import com.macao.gatewayservice.support.TestTokens;
import org.junit.jupiter.api.Test;

/** The stub backend answers "<X-User-Id>|<X-Username>" exactly as it received them, "-" when absent. */
class UserHeadersFilterTest extends GatewayTestBase {

    @Test
    void forwardsTheUserFromTheToken() {
        client.get().uri("/api/echo/x").headers(h -> h.setBearerAuth(TestTokens.valid())).exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo(TestTokens.USER_ID + "|" + TestTokens.USERNAME);
    }

    @Test
    void replacesUserHeadersSentByTheClient() {
        client.get().uri("/api/echo/x")
                .headers(h -> {
                    h.setBearerAuth(TestTokens.valid());
                    h.set(UserHeadersFilter.USER_ID, "999");
                    h.set(UserHeadersFilter.USERNAME, "admin");
                })
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo(TestTokens.USER_ID + "|" + TestTokens.USERNAME);
    }

    @Test
    void removesUserHeadersOnPublicRoutes() {
        client.post().uri("/api/auth/login")
                .headers(h -> {
                    h.set(UserHeadersFilter.USER_ID, "999");
                    h.set(UserHeadersFilter.USERNAME, "admin");
                })
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("-|-");
    }
}
