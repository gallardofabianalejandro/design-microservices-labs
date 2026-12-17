package com.eshop.bff.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.bff.application.usecase.OrderDetailService;
import com.eshop.bff.domain.model.Order;
import com.eshop.bff.domain.model.OrderLine;
import com.eshop.bff.domain.model.Paged;
import com.eshop.bff.domain.model.Product;
import com.eshop.bff.domain.model.ProductResult;
import com.eshop.bff.domain.model.UserCredentials;
import com.eshop.bff.domain.port.in.CatalogQueries;
import com.eshop.bff.domain.port.in.OrderQueries;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderDetailServiceTest {

    private static final UserCredentials CREDENTIALS = new UserCredentials("Bearer t");
    private static final UUID ID = UUID.fromString("0b0e6c1e-5f6e-4a43-9a3e-1c1f3f0b9a11");

    private static Order order(List<OrderLine> lines) {
        return new Order(ID, "CONFIRMED", null, "30.00", "USD", Instant.parse("2026-12-01T10:00:00Z"), lines);
    }

    private static OrderLine line(long productId) {
        return new OrderLine(productId, "P" + productId, "10.00", 1, "10.00");
    }

    private static final class FakeCatalog implements CatalogQueries {
        final List<Collection<Long>> calls = new ArrayList<>();
        Map<Long, ProductResult> answer = Map.of();

        public Paged<Product> products(int page, int size, UserCredentials c) {
            throw new UnsupportedOperationException();
        }

        public Optional<Product> product(String id, UserCredentials c) {
            throw new UnsupportedOperationException();
        }

        public Map<Long, ProductResult> productsByIds(Collection<Long> ids, UserCredentials c) {
            calls.add(List.copyOf(ids));
            return answer;
        }
    }

    private static OrderQueries ordering(Optional<Order> found) {
        return new OrderQueries() {
            public List<Order> orders(UserCredentials c) {
                return List.of();
            }

            public Optional<Order> order(String id, UserCredentials c) {
                return found;
            }
        };
    }

    @Test
    void detail_whenOrderHasLines_thenCatalogIsCalledOnceForAllProductsAndEachLineGetsItsResult() {
        var catalog = new FakeCatalog();
        var found = new Product(1, "P1", null, "12.00", "USD", "p1.png");
        var answer = new LinkedHashMap<Long, ProductResult>();
        answer.put(1L, new ProductResult.Found(found));
        answer.put(2L, new ProductResult.Missing());
        catalog.answer = answer;
        var service = new OrderDetailService(ordering(Optional.of(order(List.of(line(1), line(2))))), catalog);

        var detail = service.detail(ID.toString(), CREDENTIALS).orElseThrow();

        assertThat(catalog.calls).hasSize(1);
        assertThat(detail.lines()).hasSize(2);
        assertThat(detail.lines().get(0).product()).isInstanceOf(ProductResult.Found.class);
        assertThat(detail.lines().get(1).product()).isInstanceOf(ProductResult.Missing.class);
        assertThat(detail.partial()).isFalse();
    }

    @Test
    void detail_whenCatalogIsUnavailable_thenTheOrderStillComesBackMarkedPartial() {
        var catalog = new FakeCatalog();
        catalog.answer = Map.of(1L, new ProductResult.Unavailable());
        var service = new OrderDetailService(ordering(Optional.of(order(List.of(line(1))))), catalog);

        var detail = service.detail(ID.toString(), CREDENTIALS).orElseThrow();

        assertThat(detail.partial()).isTrue();
        assertThat(detail.order().total()).isEqualTo("30.00");
    }

    @Test
    void detail_whenOrderDoesNotExist_thenEmptyAndCatalogIsNotCalled() {
        var catalog = new FakeCatalog();

        assertThat(new OrderDetailService(ordering(Optional.empty()), catalog).detail(ID.toString(), CREDENTIALS)).isEmpty();
        assertThat(catalog.calls).isEmpty();
    }

    @Test
    void detail_whenOrderHasNoLines_thenCatalogIsNotCalled() {
        var catalog = new FakeCatalog();

        var detail = new OrderDetailService(ordering(Optional.of(order(List.of()))), catalog)
                .detail(ID.toString(), CREDENTIALS).orElseThrow();

        assertThat(detail.lines()).isEmpty();
        assertThat(catalog.calls).isEmpty();
    }
}
