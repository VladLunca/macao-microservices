package com.macao.gatewayservice.support;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/** Signs tokens the way auth-service does, so the gateway is tested against real RS256 JWTs. */
public final class TestTokens {

    public static final String ISSUER = "macao-auth";
    public static final String USER_ID = "42";
    public static final String USERNAME = "ana";

    private static final String KEY_ID = "test-key";

    /** The key the gateway trusts: its public half is served by {@link StubBackend}. */
    private static final RSAKey TRUSTED_KEY = generate();

    /** Same kid, different key pair: a forged token that looks right but whose signature fails. */
    private static final RSAKey FORGED_KEY = generate();

    private TestTokens() {
    }

    public static String publicJwks() {
        return new JWKSet(TRUSTED_KEY.toPublicJWK()).toString();
    }

    public static String valid() {
        return sign(TRUSTED_KEY, ISSUER, Instant.now().plus(Duration.ofHours(1)));
    }

    public static String expired() {
        // Well past the 60 seconds of clock skew the gateway tolerates
        return sign(TRUSTED_KEY, ISSUER, Instant.now().minus(Duration.ofMinutes(10)));
    }

    public static String fromIssuer(String issuer) {
        return sign(TRUSTED_KEY, issuer, Instant.now().plus(Duration.ofHours(1)));
    }

    public static String signedWithForgedKey() {
        return sign(FORGED_KEY, ISSUER, Instant.now().plus(Duration.ofHours(1)));
    }

    private static String sign(RSAKey key, String issuer, Instant expiresAt) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject(USER_ID)
                .claim("username", USERNAME)
                .issueTime(Date.from(expiresAt.minus(Duration.ofHours(1))))
                .expirationTime(Date.from(expiresAt))
                .build();
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
        try {
            jwt.sign(new RSASSASigner(key));
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
        return jwt.serialize();
    }

    private static RSAKey generate() {
        try {
            return new RSAKeyGenerator(2048).keyID(KEY_ID).generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }
}
