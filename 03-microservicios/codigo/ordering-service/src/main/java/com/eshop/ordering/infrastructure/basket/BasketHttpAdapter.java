package com.eshop.ordering.infrastructure.basket;

import com.eshop.ordering.domain.exception.CartUnavailableException;
import com.eshop.ordering.domain.model.CartSnapshot;
import com.eshop.ordering.domain.model.OrderLine;
import com.eshop.ordering.domain.port.out.CartClient;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/** Lee el carrito por HTTP con el token del usuario; la lectura (GET) se reintenta. */
@Component
class BasketHttpAdapter implements CartClient {

    private static final String DEFAULT_COLOR = "Blue";

    private final BasketApi api;

    BasketHttpAdapter(BasketApi api) {
        this.api = api;
    }

    @Override
    @Retry(name = "basket")
    @CircuitBreaker(name = "basket", fallbackMethod = "currentCircuitOpen")
    public CartSnapshot current() {
        try {
            var payload = api.get();
            var lines = payload.items().stream()
                    .map(l -> new OrderLine(l.productId(), l.name(), l.unitPrice(), DEFAULT_COLOR, l.quantity()))
                    .toList();
            return new CartSnapshot(lines, payload.version());
        } catch (RestClientException e) {
            throw new CartUnavailableException("El carrito no responde", e);
        }
    }

    @SuppressWarnings("unused")
    private CartSnapshot currentCircuitOpen(CallNotPermittedException e) {
        throw new CartUnavailableException("Carrito en pausa: demasiados fallos seguidos", e);
    }

}
