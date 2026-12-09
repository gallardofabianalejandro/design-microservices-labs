package com.eshop.monolith.domain.port.out;

import com.eshop.monolith.domain.model.AppUser;

import java.util.Optional;

/** Puerto de salida -- implementación JPA en infrastructure/persistence/. */
public interface UserRepository {

    /**
     * Inserta un usuario nuevo; nunca pisa uno existente.
     *
     * @throws com.eshop.monolith.domain.exception.UsernameAlreadyExistsException si el username o el id ya existen
     */
    AppUser save(AppUser user);

    Optional<AppUser> findByUsername(String username);

    boolean existsByUsername(String username);
}
