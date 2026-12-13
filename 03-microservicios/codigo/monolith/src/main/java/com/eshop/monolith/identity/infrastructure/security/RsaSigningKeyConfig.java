package com.eshop.monolith.identity.infrastructure.security;

import com.eshop.monolith.identity.infrastructure.config.SigningKeyProperties;
import com.nacionservicios.emv.jwt.autoconfigure.JwtProperties;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.proc.DefaultJOSEObjectTypeVerifier;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import java.security.KeyFactory;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtTypeValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;

/** Par RSA de identity: firma con la clave actual (RS256) y publica en el JWKS solo claves publicas (actual + anterior). */
@Configuration
@EnableConfigurationProperties(SigningKeyProperties.class)
public class RsaSigningKeyConfig {

    @Bean
    RSAKey signingKey(SigningKeyProperties properties) throws JOSEException {
        var pem = properties.privatePem();
        if (pem == null || pem.isBlank()) {
            if (properties.required()) {
                throw new IllegalStateException("app.auth.signing-key.private-pem es obligatorio en este perfil");
            }
            return new RSAKeyGenerator(2048).keyUse(KeyUse.SIGNATURE).keyIDFromThumbprint(true).generate();
        }
        return fromPem(pem);
    }

    @Bean
    JWKSet publishedKeys(RSAKey signingKey, SigningKeyProperties properties) {
        var keys = new ArrayList<JWK>(List.of(signingKey.toPublicJWK()));
        var previous = properties.previousPublicPem();
        if (previous != null && !previous.isBlank()) {
            keys.add(publicFromPem(previous));
        }
        return new JWKSet(keys);
    }

    @Bean
    JwtEncoder accessTokenEncoder(RSAKey signingKey) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKey)));
    }

    @Bean
    JwtDecoder accessTokenDecoder(JWKSet publishedKeys, JwtProperties jwt, SigningKeyProperties properties) {
        var processor = new DefaultJWTProcessor<SecurityContext>();
        processor.setJWSTypeVerifier(new DefaultJOSEObjectTypeVerifier<>(new JOSEObjectType("at+jwt")));
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, new ImmutableJWKSet<>(publishedKeys)));
        var decoder = new NimbusJwtDecoder(processor);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(), new JwtIssuerValidator(jwt.issuer()), new JwtTypeValidator("at+jwt"),
                audience(properties.audience())));
        return decoder;
    }

    @Bean
    RouterFunction<ServerResponse> jwksEndpoint(JWKSet publishedKeys) {
        var json = publishedKeys.toPublicJWKSet().toJSONObject();
        return RouterFunctions.route()
                .GET("/.well-known/jwks.json", request -> ServerResponse.ok()
                        .contentType(MediaType.APPLICATION_JSON)
                        .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                        .body(json))
                .build();
    }

    private static OAuth2TokenValidator<Jwt> audience(String expected) {
        var error = new OAuth2Error("invalid_token", "audience invalida", null);
        return jwt -> jwt.getAudience() != null && jwt.getAudience().contains(expected)
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(error);
    }

    static RSAKey fromPem(String pem) {
        try {
            var factory = KeyFactory.getInstance("RSA");
            var privateKey = (RSAPrivateCrtKey) factory.generatePrivate(new PKCS8EncodedKeySpec(decode(pem)));
            var publicKey = (RSAPublicKey) factory.generatePublic(new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent()));
            return new RSAKey.Builder(publicKey).privateKey(privateKey).keyUse(KeyUse.SIGNATURE).keyIDFromThumbprint().build();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException | JOSEException | IllegalArgumentException e) {
            throw new IllegalStateException("app.auth.signing-key.private-pem no es una clave RSA PKCS#8 valida", e);
        }
    }

    static RSAKey publicFromPem(String pem) {
        try {
            var publicKey = (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(decode(pem)));
            return new RSAKey.Builder(publicKey).keyUse(KeyUse.SIGNATURE).keyIDFromThumbprint().build();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException | JOSEException | IllegalArgumentException e) {
            throw new IllegalStateException("app.auth.signing-key.previous-public-pem no es una clave RSA X.509 valida", e);
        }
    }

    private static byte[] decode(String pem) {
        return Base64.getDecoder().decode(pem.replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", ""));
    }
}
