package com.macao.authservice.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.macao.authservice.TestcontainersConfiguration;
import com.macao.authservice.configurations.TestJwtConfiguration;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.RSAKey;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestJwtConfiguration.class})
class AuthControllerTest {

    private static final String PASSWORD = "parola123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RSAKey signingKey;

    @Test
    void registerReturnsSignedToken() throws Exception {
        String username = uniqueUsername();

        String body = register(username, username + "@test.ro", PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andExpect(jsonPath("$.user.username").value(username))
                .andReturn().getResponse().getContentAsString();

        // The token must verify with the public key alone, exactly as the gateway will do it
        Jwt jwt = decoder().decode(JsonPath.read(body, "$.accessToken"));
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("macao-auth");
        assertThat(jwt.getSubject()).isEqualTo(JsonPath.read(body, "$.user.id").toString());
        assertThat(jwt.getClaimAsString("username")).isEqualTo(username);
    }

    @Test
    void registerRejectsTakenUsername() throws Exception {
        String username = uniqueUsername();
        register(username, username + "@test.ro", PASSWORD).andExpect(status().isCreated());

        register(username, "other-" + username + "@test.ro", PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Username is already taken"));
    }

    @Test
    void registerRejectsTakenEmail() throws Exception {
        String username = uniqueUsername();
        register(username, username + "@test.ro", PASSWORD).andExpect(status().isCreated());

        register(uniqueUsername(), username + "@test.ro", PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Email is already registered"));
    }

    @Test
    void registerValidatesInput() throws Exception {
        register("a@b", "not-an-email", "short").andExpect(status().isBadRequest());
    }

    @Test
    void loginWorksWithUsernameOrEmail() throws Exception {
        String username = uniqueUsername();
        register(username, username + "@test.ro", PASSWORD).andExpect(status().isCreated());

        login(username, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value(username));
        login(username + "@test.ro", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value(username));
    }

    @Test
    void loginRejectsWrongPasswordAndUnknownUserTheSameWay() throws Exception {
        String username = uniqueUsername();
        register(username, username + "@test.ro", PASSWORD).andExpect(status().isCreated());

        login(username, "wrong-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid login or password"));
        login("nobody_" + username, PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid login or password"));
    }

    @Test
    void jwksServesOnlyThePublicKey() throws Exception {
        mockMvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].kid").value(signingKey.getKeyID()))
                .andExpect(jsonPath("$.keys[0].n").exists())
                // "d" is the private exponent: it must never be published
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }

    private ResultActions register(String username, String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "%s", "email": "%s", "password": "%s"}
                        """.formatted(username, email, password)));
    }

    private ResultActions login(String login, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"login": "%s", "password": "%s"}
                        """.formatted(login, password)));
    }

    private NimbusJwtDecoder decoder() throws JOSEException {
        return NimbusJwtDecoder.withPublicKey(signingKey.toRSAPublicKey()).build();
    }

    private static String uniqueUsername() {
        return "user_" + UUID.randomUUID().toString().substring(0, 8);
    }
}
