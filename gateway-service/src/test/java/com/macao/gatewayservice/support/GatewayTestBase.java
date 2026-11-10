package com.macao.gatewayservice.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "eureka.client.enabled=false")
@AutoConfigureWebTestClient
@Import(GatewayTestBase.StubRoutes.class)
public abstract class GatewayTestBase {

    @Autowired
    protected WebTestClient client;

    @DynamicPropertySource
    static void useStubBackend(DynamicPropertyRegistry registry) {
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                () -> StubBackend.url() + "/.well-known/jwks.json");
    }

    @TestConfiguration
    static class StubRoutes {

        // Before the real /api/auth/** route, which needs Eureka
        @Bean
        RouteLocator stubRoutes(RouteLocatorBuilder routes) {
            return routes.routes()
                    .route("stub-echo", route -> route.order(-1).path("/api/echo/**").uri(StubBackend.url()))
                    .route("stub-auth", route -> route.order(-1).path("/api/auth/**").uri(StubBackend.url()))
                    .build();
        }
    }
}
