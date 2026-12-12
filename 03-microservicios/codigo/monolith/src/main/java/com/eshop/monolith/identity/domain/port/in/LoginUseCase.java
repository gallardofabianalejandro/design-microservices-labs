package com.eshop.monolith.identity.domain.port.in;

import com.eshop.monolith.identity.domain.model.AuthTokens;

public interface LoginUseCase {

    AuthTokens login(String username, String rawPassword);
}
