package com.eshop.gateway.support;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.web.client.RestClient;

/** Tokens HS256 (modo secreto del starter en el perfil test) y cliente HTTP que no lanza por 4xx/5xx. */
public final class GatewayTestSupport {

    public static final String SECRET = "test-only-secret-test-only-secret-0123456789";

    private GatewayTestSupport() { }

    public static String token(String secret, Instant expires, String user) {
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var claims = JwtClaimsSet.builder()
                .issuer("ecosystem")
                .subject(user)
                .issuedAt(expires.minusSeconds(900))
                .expiresAt(expires)
                .claim("roles", List.of("USER"))
                .build();
        return new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    public static String validToken(String user) {
        return token(SECRET, Instant.now().plusSeconds(600), user);
    }

    public static ResponseEntity<String> call(RestClient client, HttpMethod method, String uri, String bearer) {
        var request = client.method(method).uri(uri);
        if (bearer != null) {
            request = request.header("Authorization", "Bearer " + bearer);
        }
        return request.retrieve().onStatus(status -> true, (req, res) -> { }).toEntity(String.class);
    }
}
