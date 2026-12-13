package com.eshop.monolith.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.monolith.identity.infrastructure.config.SigningKeyProperties;
import com.nacionservicios.emv.jwt.autoconfigure.JwtProperties;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;

class RsaSigningKeyConfigTest {

    private static JwtProperties jwt() {
        return new JwtProperties(true, "x".repeat(32), "ecosystem", Duration.ofMinutes(15), Duration.ofDays(7), List.of());
    }

    @Test
    void signingKey_whenNoPemConfigured_thenGeneratesOneAndTokensVerifyWithItsPublicKey() throws Exception {
        var config = new RsaSigningKeyConfig();
        var key = config.signingKey(new SigningKeyProperties(null));
        var tokens = new RsaAccessTokens(config.accessTokenEncoder(key), jwt());

        var jwt = config.accessTokenDecoder(key, jwt()).decode(tokens.issue("ana", List.of("USER")));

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

        var first = config.signingKey(new SigningKeyProperties(pem));
        var second = config.signingKey(new SigningKeyProperties(pem));

        assertThat(first.getKeyID()).isEqualTo(second.getKeyID());
        assertThat(first.toPublicJWK().toJSONString()).doesNotContain("\"d\"");
    }

    @Test
    void signingKey_whenPemIsGarbage_thenFailsAtStartup() {
        var config = new RsaSigningKeyConfig();

        assertThatThrownBy(() -> config.signingKey(new SigningKeyProperties("no-es-una-clave")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void accessTokenDecoder_whenSignedByAnotherKey_thenRejects() throws Exception {
        var config = new RsaSigningKeyConfig();
        var mine = config.signingKey(new SigningKeyProperties(null));
        var other = config.signingKey(new SigningKeyProperties(null));
        var forged = new RsaAccessTokens(config.accessTokenEncoder(other), jwt()).issue("ana", List.of());

        var decoder = config.accessTokenDecoder(mine, jwt());

        assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(JwtException.class);
    }
}
