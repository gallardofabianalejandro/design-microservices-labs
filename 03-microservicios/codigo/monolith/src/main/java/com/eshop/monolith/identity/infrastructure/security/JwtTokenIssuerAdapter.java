package com.eshop.monolith.identity.infrastructure.security;

import com.eshop.monolith.identity.domain.model.AppUser;
import com.eshop.monolith.identity.domain.model.Role;
import com.eshop.monolith.identity.domain.port.out.TokenIssuer;
import com.nacionservicios.emv.jwt.autoconfigure.JwtProperties;
import com.nacionservicios.emv.jwt.token.InvalidTokenException;
import com.nacionservicios.emv.jwt.token.JwtTokenService;
import java.time.Duration;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
class JwtTokenIssuerAdapter implements TokenIssuer {

    private final JwtTokenService tokens;
    private final JwtProperties properties;
    private final RsaAccessTokens accessTokens;

    JwtTokenIssuerAdapter(JwtTokenService tokens, JwtProperties properties, RsaAccessTokens accessTokens) {
        this.tokens = tokens;
        this.properties = properties;
        this.accessTokens = accessTokens;
    }

    @Override
    public String issueAccessToken(AppUser user) {
        return accessTokens.issue(user.username(), user.roles().stream().map(Role::name).sorted().toList());
    }

    @Override
    public String issueRefreshToken(AppUser user) {
        return tokens.issueRefreshToken(user.username());
    }

    @Override
    public Optional<String> usernameOfRefreshToken(String refreshToken) {
        try {
            return Optional.of(tokens.parseRefresh(refreshToken).subject());
        } catch (InvalidTokenException e) {
            return Optional.empty();
        }
    }

    @Override
    public Duration refreshTtl() {
        return properties.refreshTokenTtl();
    }
}
