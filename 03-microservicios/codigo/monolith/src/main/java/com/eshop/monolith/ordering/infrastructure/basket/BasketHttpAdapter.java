package com.eshop.monolith.ordering.infrastructure.basket;

import com.eshop.monolith.ordering.domain.exception.CartChangedException;
import com.eshop.monolith.ordering.domain.exception.CartUnavailableException;
import com.eshop.monolith.ordering.domain.model.CartSnapshot;
import com.eshop.monolith.ordering.domain.model.OrderLine;
import com.eshop.monolith.ordering.domain.port.out.CartClient;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

/**
 * Lee y vacia el carrito por HTTP con el token del usuario. La lectura (GET) se reintenta; el vaciado (DELETE con
 * If-Match) no: si falla, el checkout ya guardo el pedido y el reintento del cliente lo vuelve a intentar.
 */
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

    @Override
    @CircuitBreaker(name = "basket", fallbackMethod = "clearCircuitOpen")
    public void clear(long version) {
        try {
            api.clear("\"" + version + "\"");
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.PRECONDITION_FAILED) {
                throw new CartChangedException("El carrito cambio (version " + version + ")");
            }
            throw new CartUnavailableException("El carrito rechazo el vaciado: " + e.getStatusCode(), e);
        } catch (RestClientException e) {
            throw new CartUnavailableException("El carrito no responde", e);
        }
    }

    @SuppressWarnings("unused")
    private CartSnapshot currentCircuitOpen(CallNotPermittedException e) {
        throw new CartUnavailableException("Carrito en pausa: demasiados fallos seguidos", e);
    }

    @SuppressWarnings("unused")
    private void clearCircuitOpen(long version, CallNotPermittedException e) {
        throw new CartUnavailableException("Carrito en pausa: demasiados fallos seguidos", e);
    }
}
