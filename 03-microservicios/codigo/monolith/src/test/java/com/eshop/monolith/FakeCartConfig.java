package com.eshop.monolith;

import com.eshop.monolith.ordering.domain.exception.CartChangedException;
import com.eshop.monolith.ordering.domain.exception.CartUnavailableException;
import com.eshop.monolith.ordering.domain.model.CartSnapshot;
import com.eshop.monolith.ordering.domain.model.OrderLine;
import com.eshop.monolith.ordering.domain.port.out.CartClient;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.context.SecurityContextHolder;

/** Carrito en memoria por usuario del token, para las pruebas que no son del cliente HTTP. */
@TestConfiguration
public class FakeCartConfig {

    public static final class FakeCarts implements CartClient {
        private final Map<String, CartSnapshot> carts = new ConcurrentHashMap<>();
        private volatile boolean down;

        public void down(boolean value) {
            this.down = value;
        }

        private static String user() {
            return SecurityContextHolder.getContext().getAuthentication().getName();
        }

        public void put(String user, int productId, int quantity) {
            var line = new OrderLine(productId, "Producto " + productId, new BigDecimal("19.99"), "Blue", quantity);
            carts.put(user, new CartSnapshot(List.of(line), 1));
        }

        private void failIfDown() {
            if (down) {
                throw new CartUnavailableException("simulado");
            }
        }

        public boolean isEmpty(String user) {
            return !carts.containsKey(user);
        }

        @Override
        public CartSnapshot current() {
            failIfDown();
            return carts.getOrDefault(user(), new CartSnapshot(List.of(), 0));
        }

        @Override
        public void clear(long version) {
            failIfDown();
            var now = carts.get(user());
            if (now != null && now.version() != version) {
                throw new CartChangedException("cambio");
            }
            carts.remove(user());
        }
    }

    @Bean
    @Primary
    FakeCarts fakeCarts() {
        return new FakeCarts();
    }
}
