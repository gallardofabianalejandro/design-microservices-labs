package com.eshop.bff.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.bff.application.usecase.CartQueriesService;
import com.eshop.bff.application.usecase.OrderQueriesService;
import com.eshop.bff.domain.exception.InvalidQueryArgumentException;
import com.eshop.bff.domain.model.Cart;
import com.eshop.bff.domain.model.Order;
import com.eshop.bff.domain.model.UserCredentials;
import com.eshop.bff.domain.port.out.OrderingClient;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderAndCartQueriesServiceTest {

    private static final UserCredentials CREDENTIALS = new UserCredentials("Bearer t");
    private static final UUID ID = UUID.fromString("0b0e6c1e-5f6e-4a43-9a3e-1c1f3f0b9a11");

    private final List<Integer> pageSizes = new ArrayList<>();

    private final OrderingClient ordering = new OrderingClient() {
        @Override
        public List<Order> list(int size, UserCredentials credentials) {
            pageSizes.add(size);
            return List.of(new Order(ID, "CONFIRMED", null, "1.00", "USD", Instant.EPOCH, null));
        }

        @Override
        public Optional<Order> find(UUID id, UserCredentials credentials) {
            return id.equals(ID) ? Optional.of(new Order(ID, "CONFIRMED", null, "1.00", "USD", Instant.EPOCH, List.of())) : Optional.empty();
        }
    };

    @Test
    void orders_whenCalled_thenUsesConfiguredPageSize() {
        var orders = new OrderQueriesService(ordering, 25).orders(CREDENTIALS);

        assertThat(orders).hasSize(1);
        assertThat(pageSizes).containsExactly(25);
    }

    @Test
    void order_whenIdIsUuid_thenDelegates() {
        var service = new OrderQueriesService(ordering, 25);

        assertThat(service.order(ID.toString(), CREDENTIALS)).isPresent();
        assertThat(service.order(UUID.randomUUID().toString(), CREDENTIALS)).isEmpty();
    }

    @Test
    void order_whenIdIsNotUuid_thenInvalidArgument() {
        assertThatThrownBy(() -> new OrderQueriesService(ordering, 25).order("nope", CREDENTIALS))
                .isInstanceOf(InvalidQueryArgumentException.class);
    }

    @Test
    void cart_whenCalled_thenReturnsBasketCart() {
        var cart = new Cart(List.of(), "0.00", "USD", 1);

        assertThat(new CartQueriesService(credentials -> cart).cart(CREDENTIALS)).isSameAs(cart);
    }

    @Test
    void userCredentials_whenPrinted_thenTokenIsNotLeaked() {
        assertThat(new UserCredentials("Bearer secret-token").toString()).doesNotContain("secret-token");
    }

    @Test
    void order_whenLinesGiven_thenListIsCopied() {
        var lines = new ArrayList<com.eshop.bff.domain.model.OrderLine>();
        var order = new Order(ID, "X", null, "1", "USD", Instant.EPOCH, lines);
        lines.add(new com.eshop.bff.domain.model.OrderLine(1, "n", "1", 1, "1"));

        assertThat(order.lines()).isEmpty();
    }
}
