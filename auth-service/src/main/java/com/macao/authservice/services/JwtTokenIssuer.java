package com.macao.authservice.services;

import com.macao.authservice.configurations.JwtProperties;
import com.macao.authservice.entities.User;
import com.nimbusds.jose.jwk.RSAKey;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** RS256-signed JWT, verified by the gateway with the public key from /.well-known/jwks.json. */
@Service
public class JwtTokenIssuer implements TokenIssuer {

    private final JwtEncoder encoder;
    private final RSAKey signingKey;
    private final JwtProperties properties;

    public JwtTokenIssuer(JwtEncoder encoder, RSAKey signingKey, JwtProperties properties) {
        this.encoder = encoder;
        this.signingKey = signingKey;
        this.properties = properties;
    }

    @Override
    public IssuedToken issue(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(user.getId().toString())
                .claim("username", user.getUsername())
                .issuedAt(now)
                .expiresAt(now.plus(properties.expiration()))
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(signingKey.getKeyID()).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, properties.expiration().toSeconds());
    }
}
