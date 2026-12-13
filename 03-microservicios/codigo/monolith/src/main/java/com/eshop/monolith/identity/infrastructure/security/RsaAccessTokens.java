package com.eshop.monolith.identity.infrastructure.security;

import com.eshop.monolith.identity.infrastructure.config.SigningKeyProperties;
import com.nacionservicios.emv.jwt.autoconfigure.JwtProperties;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/** Emite el access token (RS256): lo validan los demas servicios con la clave publica del JWKS. */
@Component
public class RsaAccessTokens {

    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final SigningKeyProperties signing;

    public RsaAccessTokens(JwtEncoder encoder, JwtProperties properties, SigningKeyProperties signing) {
        this.encoder = encoder;
        this.properties = properties;
        this.signing = signing;
    }

    public String issue(String subject, List<String> roles) {
        var now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .audience(List.of(signing.audience()))
                .subject(subject)
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(properties.accessTokenTtl()))
                .claim("roles", roles)
                .build();
        var header = JwsHeader.with(SignatureAlgorithm.RS256).type("at+jwt").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
