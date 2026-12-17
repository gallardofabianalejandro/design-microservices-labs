package com.eshop.bff.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.bff.application.usecase.CatalogQueriesService;
import com.eshop.bff.domain.exception.InvalidQueryArgumentException;
import com.eshop.bff.domain.exception.UpstreamUnavailableException;
import com.eshop.bff.domain.model.Paged;
import com.eshop.bff.domain.model.Product;
import com.eshop.bff.domain.model.ProductResult;
import com.eshop.bff.domain.model.UserCredentials;
import com.eshop.bff.domain.port.out.CatalogClient;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CatalogQueriesServiceTest {

    private static final UserCredentials CREDENTIALS = new UserCredentials("Bearer t");

    private static Product product(long id) {
        return new Product(id, "P" + id, null, "1.00", "USD", null);
    }

    /** Catalogo falso: ids pares existen, 13 falla, el resto no existe; registra pedidos y concurrencia. */
    private static final class FakeCatalog implements CatalogClient {
        final List<List<Long>> calls = new CopyOnWriteArrayList<>();
        final Set<String> tokens = ConcurrentHashMap.newKeySet();
        final AtomicInteger inFlight = new AtomicInteger();
        final AtomicInteger peak = new AtomicInteger();

        @Override
        public Paged<Product> list(int page, int size, UserCredentials credentials) {
            return new Paged<>(List.of(product(2)), page, size, 1);
        }

        @Override
        public Optional<Product> find(long id, UserCredentials credentials) {
            return id % 2 == 0 ? Optional.of(product(id)) : Optional.empty();
        }

        @Override
        public List<Product> findByIds(java.util.Collection<Long> ids, UserCredentials credentials) {
            calls.add(List.copyOf(ids));
            tokens.add(credentials.authorization());
            peak.accumulateAndGet(inFlight.incrementAndGet(), Math::max);
            try {
                Thread.sleep(30);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                inFlight.decrementAndGet();
            }
            if (ids.contains(13L)) {
                throw new UpstreamUnavailableException("catalog", new RuntimeException("boom"));
            }
            return ids.stream().filter(id -> id % 2 == 0).map(CatalogQueriesServiceTest::product).toList();
        }
    }

    @Test
    void productsByIds_whenMixedOutcomes_thenFoundAndMissingFromOneCall() {
        var catalog = new FakeCatalog();
        var results = new CatalogQueriesService(catalog, 4).productsByIds(List.of(2L, 3L, 4L), CREDENTIALS);

        assertThat(results.get(2L)).isInstanceOf(ProductResult.Found.class);
        assertThat(results.get(3L)).isInstanceOf(ProductResult.Missing.class);
        assertThat(results.get(4L)).isInstanceOf(ProductResult.Found.class);
        assertThat(catalog.calls).as("una sola llamada a catalog").hasSize(1);
    }

    @Test
    void productsByIds_whenCatalogFailsForTheBatch_thenEveryIdOfThatBatchIsUnavailable() {
        var results = new CatalogQueriesService(new FakeCatalog(), 4).productsByIds(List.of(2L, 13L), CREDENTIALS);

        assertThat(results.values()).allSatisfy(r -> assertThat(r).isInstanceOf(ProductResult.Unavailable.class));
    }

    @Test
    void productsByIds_whenDuplicatedIds_thenCatalogReceivesEachOnce() {
        var catalog = new FakeCatalog();

        new CatalogQueriesService(catalog, 4).productsByIds(List.of(2L, 2L, 4L, 4L, 2L), CREDENTIALS);

        assertThat(catalog.calls).containsExactly(List.of(2L, 4L));
    }

    @Test
    void productsByIds_whenMoreThanOneBatch_thenSplitsIn100AndConcurrencyNeverExceedsLimit() {
        var catalog = new FakeCatalog();
        var ids = java.util.stream.LongStream.rangeClosed(1, 250).filter(i -> i != 13).boxed().toList();

        var results = new CatalogQueriesService(catalog, 2).productsByIds(ids, CREDENTIALS);

        assertThat(results).hasSize(249);
        assertThat(catalog.calls).hasSize(3).allSatisfy(c -> assertThat(c.size()).isLessThanOrEqualTo(100));
        assertThat(catalog.peak.get()).isBetween(1, 2);
        assertThat(catalog.tokens).containsExactly("Bearer t");
    }

    @Test
    void productsByIds_whenNoIds_thenEmptyAndNoCalls() {
        var catalog = new FakeCatalog();

        assertThat(new CatalogQueriesService(catalog, 2).productsByIds(List.of(), CREDENTIALS)).isEmpty();
        assertThat(catalog.calls).isEmpty();
    }

    @Test
    void constructor_whenConcurrencyBelowOne_thenRejected() {
        assertThatThrownBy(() -> new CatalogQueriesService(new FakeCatalog(), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void products_whenPageOrSizeOutOfRange_thenInvalidArgument() {
        var service = new CatalogQueriesService(new FakeCatalog(), 2);

        assertThatThrownBy(() -> service.products(-1, 20, CREDENTIALS)).isInstanceOf(InvalidQueryArgumentException.class);
        assertThatThrownBy(() -> service.products(0, 0, CREDENTIALS)).isInstanceOf(InvalidQueryArgumentException.class);
        assertThatThrownBy(() -> service.products(0, 101, CREDENTIALS)).isInstanceOf(InvalidQueryArgumentException.class);
    }

    @Test
    void products_whenValid_thenDelegatesToCatalog() {
        var page = new CatalogQueriesService(new FakeCatalog(), 2).products(1, 5, CREDENTIALS);

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.content()).hasSize(1);
    }

    @Test
    void product_whenIdNotNumeric_thenInvalidArgument() {
        var service = new CatalogQueriesService(new FakeCatalog(), 2);

        assertThatThrownBy(() -> service.product("abc", CREDENTIALS)).isInstanceOf(InvalidQueryArgumentException.class);
    }

    @Test
    void product_whenNumericId_thenLooksItUp() {
        var service = new CatalogQueriesService(new FakeCatalog(), 2);

        assertThat(service.product("4", CREDENTIALS)).get().extracting(Product::id).isEqualTo(4L);
        assertThat(service.product("5", CREDENTIALS)).isEmpty();
    }
}
