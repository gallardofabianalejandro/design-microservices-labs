package com.eshop.ordering.infrastructure.serviceauth;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Firma un JWT de servicio (scope internal) en cada llamada saliente que no lleve ya un Authorization. */
public class ServiceTokenInterceptor implements ClientHttpRequestInterceptor {

    private final NimbusJwtEncoder encoder;
    private final ServiceAuthProperties props;
    private final Clock clock;

    public ServiceTokenInterceptor(ServiceAuthProperties props, Clock clock) {
        var key = new SecretKeySpec(props.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        this.props = props;
        this.clock = clock;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        if (!request.getHeaders().containsHeader(HttpHeaders.AUTHORIZATION)) {
            request.getHeaders().setBearerAuth(token());
        }
        return execution.execute(request, body);
    }

    public String token() {
        var now = clock.instant();
        var claims = JwtClaimsSet.builder()
                .issuer(props.issuer())
                .subject(props.subject())
                .audience(java.util.List.of(props.audience()))
                .issuedAt(now)
                .expiresAt(now.plus(props.ttl()))
                .claim("scope", "internal")
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
