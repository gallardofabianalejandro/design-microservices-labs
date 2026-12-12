package com.eshop.monolith.identity.domain.port.in;

import com.eshop.monolith.identity.domain.model.AppUser;

public interface RegisterUserUseCase {

    AppUser register(String username, String rawPassword);
}
