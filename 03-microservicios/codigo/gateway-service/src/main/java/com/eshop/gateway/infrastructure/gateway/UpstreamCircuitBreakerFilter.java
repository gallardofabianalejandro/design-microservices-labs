package com.eshop.gateway.infrastructure.gateway;

import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.web.servlet.function.HandlerFilterFunction;
import org.springframework.web.servlet.function.HandlerFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

/** Circuit breaker que cuenta solo excepciones (conexion, I/O, timeout): una respuesta HTTP 5xx del upstream no es falla. */
final class UpstreamCircuitBreakerFilter implements HandlerFilterFunction<ServerResponse, ServerResponse> {

    private final CircuitBreakerFactory<?, ?> factory;
    private final String id;

    UpstreamCircuitBreakerFilter(CircuitBreakerFactory<?, ?> factory, String id) {
        this.factory = factory;
        this.id = id;
    }

    @Override
    public ServerResponse filter(ServerRequest request, HandlerFunction<ServerResponse> next) {
        return factory.create(id).run(() -> {
            try {
                return next.handle(request);
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new UpstreamCallException(e);
            }
        });
    }

    private static final class UpstreamCallException extends RuntimeException {
        UpstreamCallException(Throwable cause) {
            super(cause);
        }
    }
}
