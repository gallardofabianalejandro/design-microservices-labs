package com.eshop.ordering.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;

class JwtResourceSecurityConfigTest {

    private static final String SECRET = "test-only-secret-test-only-secret-0123456789";
    private static final String OTHER_SECRET = "another-secret-another-secret-0123456789";

    private final JwtResourceSecurityConfig config = new JwtResourceSecurityConfig();

    private static String token(String secret, String issuer, Instant expiresAt) throws Exception {
        var claims = new JWTClaimsSet.Builder()
                .subject("ana")
                .issuer(issuer)
                .expirationTime(Date.from(expiresAt))
                .build();
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
        return jwt.serialize();
    }

    private static JwtResourceProperties properties() {
        return new JwtResourceProperties(SECRET, "ecosystem", null);
    }

    @Test
    void jwtDecoder_whenTokenSignedWithTheSharedSecret_thenDecodesIt() throws Exception {
        var jwt = config.jwtDecoder(properties()).decode(token(SECRET, "ecosystem", Instant.now().plusSeconds(60)));

        assertThat(jwt.getSubject()).isEqualTo("ana");
    }

    @Test
    void jwtDecoder_whenSignedWithAnotherSecret_thenRejects() throws Exception {
        var decoder = config.jwtDecoder(properties());
        var forged = token(OTHER_SECRET, "ecosystem", Instant.now().plusSeconds(60));

        assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(JwtException.class);
    }

    @Test
    void jwtDecoder_whenIssuerIsNotTheExpectedOne_thenRejects() throws Exception {
        var decoder = config.jwtDecoder(properties());
        var wrongIssuer = token(SECRET, "someone-else", Instant.now().plusSeconds(60));

        assertThatThrownBy(() -> decoder.decode(wrongIssuer)).isInstanceOf(JwtException.class);
    }

    @Test
    void jwtDecoder_whenTokenExpired_thenRejects() throws Exception {
        var decoder = config.jwtDecoder(properties());
        var expired = token(SECRET, "ecosystem", Instant.now().minusSeconds(3600));

        assertThatThrownBy(() -> decoder.decode(expired)).isInstanceOf(JwtException.class);
    }

    @Test
    void properties_whenSecretIsMissingOrShort_thenFailsAtStartup() {
        assertThatThrownBy(() -> new JwtResourceProperties("", "ecosystem", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new JwtResourceProperties("corto", "ecosystem", null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void properties_whenNeitherSecretNorJwksUri_thenFailsAtStartup() {
        assertThatThrownBy(() -> new JwtResourceProperties(null, "ecosystem", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new JwtResourceProperties("corto", "ecosystem", " ")).isInstanceOf(IllegalArgumentException.class);
    }

    private static RSAKey newKey() throws Exception {
        return new RSAKeyGenerator(2048).keyID(java.util.UUID.randomUUID().toString()).generate();
    }

    private static String rsaToken(RSAKey key, String issuer, Instant expiresAt) throws Exception {
        var claims = new JWTClaimsSet.Builder().subject("ana").issuer(issuer).expirationTime(Date.from(expiresAt)).build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new com.nimbusds.jose.JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static HttpServer jwksServer(RSAKey key) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var json = new JWKSet(key.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
        server.createContext("/.well-known/jwks.json", exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, json.length);
            try (var out = exchange.getResponseBody()) {
                out.write(json);
            }
        });
        server.start();
        return server;
    }

    private static JwtResourceProperties jwksProperties(HttpServer server) {
        return new JwtResourceProperties(null, "ecosystem", "http://127.0.0.1:" + server.getAddress().getPort() + "/.well-known/jwks.json");
    }

    @Test
    void jwtDecoder_whenJwksConfigured_thenAcceptsTokenSignedWithPublishedKeyAndRejectsOthers() throws Exception {
        var trusted = newKey();
        var server = jwksServer(trusted);
        try {
            var decoder = config.jwtDecoder(jwksProperties(server));

            assertThat(decoder.decode(rsaToken(trusted, "ecosystem", Instant.now().plusSeconds(60))).getSubject()).isEqualTo("ana");
            var forged = rsaToken(newKey(), "ecosystem", Instant.now().plusSeconds(60));
            assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(JwtException.class);
            var wrongIssuer = rsaToken(trusted, "otro", Instant.now().plusSeconds(60));
            assertThatThrownBy(() -> decoder.decode(wrongIssuer)).isInstanceOf(JwtException.class);
            assertThatThrownBy(() -> decoder.decode(token(SECRET, "ecosystem", Instant.now().plusSeconds(60)))).isInstanceOf(JwtException.class);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void jwtDecoder_whenJwksUnreachable_thenFailsClosed() throws Exception {
        var key = newKey();
        var server = jwksServer(key);
        var properties = jwksProperties(server);
        server.stop(0);
        var decoder = config.jwtDecoder(properties);

        assertThatThrownBy(() -> decoder.decode(rsaToken(key, "ecosystem", Instant.now().plusSeconds(60)))).isInstanceOf(JwtException.class);
    }
}
