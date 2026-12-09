package com.eshop.monolith.domain.port.in;

import com.eshop.monolith.domain.model.AuthTokens;

public interface LoginUseCase {

    AuthTokens login(String username, String rawPassword);
}
