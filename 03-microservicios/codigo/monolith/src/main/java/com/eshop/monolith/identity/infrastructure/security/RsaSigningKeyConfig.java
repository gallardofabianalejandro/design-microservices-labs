package com.eshop.monolith.identity.infrastructure.security;

import com.eshop.monolith.identity.infrastructure.config.SigningKeyProperties;
import com.nacionservicios.emv.jwt.autoconfigure.JwtProperties;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.InvalidKeySpecException;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.UUID;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;

/** Par RSA de identity: firma los access tokens (RS256) y publica solo la parte publica en el JWKS. */
@Configuration
@EnableConfigurationProperties(SigningKeyProperties.class)
public class RsaSigningKeyConfig {

    @Bean
    RSAKey signingKey(SigningKeyProperties properties) throws JOSEException {
        var pem = properties.privatePem();
        if (pem == null || pem.isBlank()) {
            return new RSAKeyGenerator(2048).keyUse(KeyUse.SIGNATURE).keyID(UUID.randomUUID().toString()).generate();
        }
        return fromPem(pem);
    }

    @Bean
    JwtEncoder accessTokenEncoder(RSAKey signingKey) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKey)));
    }

    @Bean
    JwtDecoder accessTokenDecoder(RSAKey signingKey, JwtProperties jwt) throws JOSEException {
        var decoder = NimbusJwtDecoder.withPublicKey(signingKey.toRSAPublicKey()).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(jwt.issuer()));
        return decoder;
    }

    @Bean
    RouterFunction<ServerResponse> jwksEndpoint(RSAKey signingKey) {
        var publicSet = new JWKSet(signingKey).toPublicJWKSet().toJSONObject();
        return RouterFunctions.route()
                .GET("/.well-known/jwks.json", request -> ServerResponse.ok()
                        .contentType(MediaType.APPLICATION_JSON)
                        .cacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofMinutes(5)).cachePublic())
                        .body(publicSet))
                .build();
    }

    static RSAKey fromPem(String pem) {
        try {
            var body = pem.replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
            var factory = KeyFactory.getInstance("RSA");
            var privateKey = (RSAPrivateCrtKey) factory.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(body)));
            var publicKey = (RSAPublicKey) factory.generatePublic(new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent()));
            return new RSAKey.Builder(publicKey).privateKey(privateKey).keyUse(KeyUse.SIGNATURE)
                    .keyIDFromThumbprint().build();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException | JOSEException | IllegalArgumentException e) {
            throw new IllegalStateException("app.auth.signing-key.private-pem no es una clave RSA PKCS#8 valida", e);
        }
    }
}
