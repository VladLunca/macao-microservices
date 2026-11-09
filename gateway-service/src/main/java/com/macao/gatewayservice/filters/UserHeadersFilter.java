package com.macao.gatewayservice.filters;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Tells downstream services who is calling. Services trust these headers blindly, so the
 * gateway first removes whatever the client sent and only then sets them from a verified JWT.
 */
@Component
public class UserHeadersFilter implements GlobalFilter, Ordered {

    public static final String USER_ID = "X-User-Id";
    public static final String USERNAME = "X-Username";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return exchange.getPrincipal()
                .filter(JwtAuthenticationToken.class::isInstance)
                .map(principal -> withUser(exchange, ((JwtAuthenticationToken) principal).getToken()))
                .switchIfEmpty(Mono.fromSupplier(() -> withUser(exchange, null)))
                .flatMap(chain::filter);
    }

    private static ServerWebExchange withUser(ServerWebExchange exchange, Jwt jwt) {
        return exchange.mutate()
                .request(request -> request.headers(headers -> setUserHeaders(headers, jwt)))
                .build();
    }

    private static void setUserHeaders(HttpHeaders headers, Jwt jwt) {
        headers.remove(USER_ID);
        headers.remove(USERNAME);
        if (jwt != null) {
            headers.set(USER_ID, jwt.getSubject());
            headers.set(USERNAME, jwt.getClaimAsString("username"));
        }
    }

    @Override
    public int getOrder() {
        // Before every built-in filter, in particular before the one that forwards the request
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
