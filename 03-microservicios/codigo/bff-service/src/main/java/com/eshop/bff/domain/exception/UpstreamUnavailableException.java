package com.eshop.bff.domain.exception;

/** Un servicio del que depende la consulta no respondio (timeout, caido o error del servidor). */
public class UpstreamUnavailableException extends RuntimeException {

    private final String upstream;

    public UpstreamUnavailableException(String upstream, Throwable cause) {
        super("Servicio no disponible: " + upstream, cause);
        this.upstream = upstream;
    }

    public String upstream() {
        return upstream;
    }
}
