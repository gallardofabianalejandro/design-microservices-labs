package com.eshop.bff.domain.model;

/** Credencial del usuario que consulta: el valor completo del header Authorization, que se reenvia tal cual. */
public record UserCredentials(String authorization) {

    @Override
    public String toString() {
        return "UserCredentials[***]";
    }
}
