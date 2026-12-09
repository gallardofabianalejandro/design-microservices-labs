package com.eshop.monolith.domain.port.in;

import com.eshop.monolith.domain.model.AuthTokens;

public interface RefreshTokenUseCase {

    AuthTokens refresh(String refreshToken);
}
