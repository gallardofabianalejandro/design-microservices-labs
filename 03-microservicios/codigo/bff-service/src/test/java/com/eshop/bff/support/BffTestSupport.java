package com.eshop.bff.support;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/** Tokens HS256 (modo secreto del perfil test), cliente HTTP que no lanza por 4xx/5xx y upstreams compartidos. */
public final class BffTestSupport {

    public static final String SECRET = "test-only-secret-test-only-secret-0123456789";

    public static final FakeUpstream CATALOG = new FakeUpstream();
    public static final FakeUpstream BASKET = new FakeUpstream();
    public static final FakeUpstream ORDERING = new FakeUpstream();

    private static final JsonMapper JSON = JsonMapper.builder().build();

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            CATALOG.close();
            BASKET.close();
            ORDERING.close();
        }));
    }

    private BffTestSupport() { }

    public static String validToken(String user) {
        var key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var expires = Instant.now().plusSeconds(600);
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

    /** POST /graphql con la consulta; {@code bearer} null = sin Authorization. */
    public static ResponseEntity<String> graphql(RestClient client, String bearer, String query) {
        var body = JSON.writeValueAsString(Map.of("query", query));
        var request = client.method(HttpMethod.POST).uri("/graphql")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(body);
        if (bearer != null) {
            request = request.header("Authorization", "Bearer " + bearer);
        }
        return request.retrieve().onStatus(status -> true, (req, res) -> { }).toEntity(String.class);
    }

    public static String productJson(long id) {
        return "{\"id\":" + id + ",\"name\":\"Product " + id + "\",\"description\":\"Desc " + id
                + "\",\"price\":\"10.50\",\"currency\":\"USD\",\"imageUrl\":\"http://img/" + id + ".png\"}";
    }

    public static String cartJson(long... productIds) {
        var items = new StringBuilder();
        for (long id : productIds) {
            if (!items.isEmpty()) {
                items.append(',');
            }
            items.append("{\"productId\":").append(id).append(",\"name\":\"Product ").append(id)
                    .append("\",\"unitPrice\":\"10.50\",\"quantity\":2,\"subtotal\":\"21.00\"}");
        }
        return "{\"items\":[" + items + "],\"total\":\"" + (21 * productIds.length) + ".00\",\"currency\":\"USD\",\"version\":3}";
    }
}
