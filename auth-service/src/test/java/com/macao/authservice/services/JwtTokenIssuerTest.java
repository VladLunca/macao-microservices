package com.macao.authservice.services;

import static org.assertj.core.api.Assertions.assertThat;

import com.macao.authservice.configurations.JwtProperties;
import com.macao.authservice.entities.User;
import com.macao.authservice.services.TokenIssuer.IssuedToken;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.time.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/** The JWT implementation alone, without Spring: the token must be exactly what the gateway expects. */
class JwtTokenIssuerTest {

    private static RSAKey signingKey;
    private static JwtTokenIssuer issuer;

    @BeforeAll
    static void setUp() throws JOSEException {
        signingKey = new RSAKeyGenerator(2048).keyIDFromThumbprint(true).generate();
        JwtProperties properties = new JwtProperties("macao-auth", Duration.ofMinutes(15), "not-used-here");
        issuer = new JwtTokenIssuer(
                new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKey))), signingKey, properties);
    }

    @Test
    void tokenCarriesTheClaimsTheGatewayReads() throws JOSEException {
        IssuedToken token = issuer.issue(ana());

        Jwt jwt = NimbusJwtDecoder.withPublicKey(signingKey.toRSAPublicKey()).build().decode(token.value());
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("macao-auth");
        assertThat(jwt.getSubject()).isEqualTo("7");
        assertThat(jwt.getClaimAsString("username")).isEqualTo("ana");
    }

    @Test
    void headerNamesTheKeyAndTheAlgorithm() throws JOSEException {
        IssuedToken token = issuer.issue(ana());

        Jwt jwt = NimbusJwtDecoder.withPublicKey(signingKey.toRSAPublicKey()).build().decode(token.value());
        assertThat(jwt.getHeaders()).containsEntry("alg", "RS256").containsEntry("kid", signingKey.getKeyID());
    }

    @Test
    void lifetimeComesFromTheConfiguration() throws JOSEException {
        IssuedToken token = issuer.issue(ana());

        Jwt jwt = NimbusJwtDecoder.withPublicKey(signingKey.toRSAPublicKey()).build().decode(token.value());
        assertThat(token.expiresInSeconds()).isEqualTo(900);
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(15));
    }

    private static User ana() {
        User user = new User("ana", "ana@test.ro", "hash");
        ReflectionTestUtils.setField(user, "id", 7L);
        return user;
    }
}
