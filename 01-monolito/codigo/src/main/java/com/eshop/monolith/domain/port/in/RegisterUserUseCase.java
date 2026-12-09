package com.eshop.monolith.domain.port.in;

import com.eshop.monolith.domain.model.AppUser;

public interface RegisterUserUseCase {

    AppUser register(String username, String rawPassword);
}
