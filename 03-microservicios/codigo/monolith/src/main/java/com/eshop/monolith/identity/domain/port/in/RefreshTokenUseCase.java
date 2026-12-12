package com.eshop.monolith.identity.domain.port.in;

import com.eshop.monolith.identity.domain.model.AuthTokens;

public interface RefreshTokenUseCase {

    AuthTokens refresh(String refreshToken);
}
