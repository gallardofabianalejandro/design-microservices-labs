package com.eshop.monolith.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.monolith.identity.infrastructure.config.SigningKeyProperties;
import com.nacionservicios.emv.jwt.autoconfigure.JwtProperties;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;

class RsaSigningKeyConfigTest {

    private static SigningKeyProperties props(@Nullable String pem) {
        return new SigningKeyProperties(pem, null, false, "eshop-api");
    }

    private static JwtProperties jwt() {
        return new JwtProperties(true, "x".repeat(32), "ecosystem", Duration.ofMinutes(15), Duration.ofDays(7), List.of());
    }

    @Test
    void signingKey_whenNoPemConfigured_thenGeneratesOneAndTokensVerifyWithItsPublicKey() throws Exception {
        var config = new RsaSigningKeyConfig();
        var key = config.signingKey(props(null));
        var tokens = new RsaAccessTokens(config.accessTokenEncoder(key), jwt(), props(null));

        var jwt = config.accessTokenDecoder(config.publishedKeys(key, props(null)), jwt(), props(null)).decode(tokens.issue("ana", List.of("USER")));

        assertThat(jwt.getSubject()).isEqualTo("ana");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("USER");
        assertThat(jwt.getHeaders()).containsEntry("alg", "RS256");
    }

    @Test
    void signingKey_whenPemConfigured_thenSameKeyEveryTime() throws Exception {
        var generator = java.security.KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(generator.generateKeyPair().getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----";
        var config = new RsaSigningKeyConfig();

        var first = config.signingKey(props(pem));
        var second = config.signingKey(props(pem));

        assertThat(first.getKeyID()).isEqualTo(second.getKeyID());
        assertThat(first.toPublicJWK().toJSONString()).doesNotContain("\"d\"");
    }

    @Test
    void signingKey_whenPemIsGarbage_thenFailsAtStartup() {
        var config = new RsaSigningKeyConfig();

        assertThatThrownBy(() -> config.signingKey(props("no-es-una-clave")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void accessTokenDecoder_whenSignedByAnotherKey_thenRejects() throws Exception {
        var config = new RsaSigningKeyConfig();
        var mine = config.signingKey(props(null));
        var other = config.signingKey(props(null));
        var forged = new RsaAccessTokens(config.accessTokenEncoder(other), jwt(), props(null)).issue("ana", List.of());

        var decoder = config.accessTokenDecoder(config.publishedKeys(mine, props(null)), jwt(), props(null));

        assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(JwtException.class);
    }

    @Test
    void signingKey_whenRequiredAndNoPem_thenFailsAtStartup() {
        var config = new RsaSigningKeyConfig();

        assertThatThrownBy(() -> config.signingKey(new SigningKeyProperties(null, null, true, "eshop-api")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void accessToken_whenIssued_thenHasAudienceAtJwtTypeAndThumbprintKid() throws Exception {
        var config = new RsaSigningKeyConfig();
        var key = config.signingKey(props(null));
        var jwt = config.accessTokenDecoder(config.publishedKeys(key, props(null)), jwt(), props(null))
                .decode(new RsaAccessTokens(config.accessTokenEncoder(key), jwt(), props(null)).issue("ana", List.of()));

        assertThat(jwt.getAudience()).containsExactly("eshop-api");
        assertThat(jwt.getHeaders()).containsEntry("typ", "at+jwt").containsEntry("kid", key.computeThumbprint().toString());
    }

    @Test
    void accessTokenDecoder_whenAudienceIsAnotherOne_thenRejects() throws Exception {
        var config = new RsaSigningKeyConfig();
        var key = config.signingKey(props(null));
        var otherAudience = new SigningKeyProperties(null, null, false, "otro-sistema");
        var token = new RsaAccessTokens(config.accessTokenEncoder(key), jwt(), otherAudience).issue("ana", List.of());
        var decoder = config.accessTokenDecoder(config.publishedKeys(key, props(null)), jwt(), props(null));

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rotation_whenPreviousPublicKeyIsPublished_thenTokensOfBothKeysVerify() throws Exception {
        var config = new RsaSigningKeyConfig();
        var oldKey = config.signingKey(props(null));
        var newKey = config.signingKey(props(null));
        var previousPem = Base64.getEncoder().encodeToString(oldKey.toRSAPublicKey().getEncoded());
        var rotated = new SigningKeyProperties(null, previousPem, false, "eshop-api");
        var published = config.publishedKeys(newKey, rotated);
        var decoder = config.accessTokenDecoder(published, jwt(), rotated);

        var oldToken = new RsaAccessTokens(config.accessTokenEncoder(oldKey), jwt(), rotated).issue("ana", List.of());
        var newToken = new RsaAccessTokens(config.accessTokenEncoder(newKey), jwt(), rotated).issue("ana", List.of());

        assertThat(published.getKeys()).hasSize(2).allMatch(k -> !k.isPrivate());
        assertThat(decoder.decode(oldToken).getSubject()).isEqualTo("ana");
        assertThat(decoder.decode(newToken).getSubject()).isEqualTo("ana");
    }
}
