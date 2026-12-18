package com.eshop.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.eshop.catalog.application.usecase.CatalogUseCaseImpl;
import com.eshop.catalog.domain.model.Paged;
import com.eshop.catalog.domain.model.Product;
import com.eshop.catalog.domain.port.in.ChangeProductPriceUseCase;
import com.eshop.catalog.domain.port.in.GetProductUseCase;
import com.eshop.catalog.domain.port.in.ListProductsUseCase;
import com.eshop.catalog.domain.port.out.ProductRepository;
import com.eshop.catalog.infrastructure.config.CacheConfig;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** El listado se cachea en la capa application: la segunda lectura de la misma pagina no toca la base. */
class CatalogCachingTest {

    private static final Product LANTERN = new Product(1L, "Camping Lantern", "desc", new BigDecimal("19.99"), "p8.png");

    @Configuration
    @Import({CacheConfig.class, CatalogUseCaseImpl.class})
    static class Config {
        static final ProductRepository REPOSITORY = mock(ProductRepository.class);

        @Bean
        ProductRepository products() {
            return REPOSITORY;
        }

        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager("products", "product");
        }
    }

    @Test
    void listProducts_whenSamePageTwice_thenRepositoryIsQueriedOnce() {
        var page = new Paged<>(List.of(LANTERN), 0, 20, 1);
        when(Config.REPOSITORY.findAll(0, 20)).thenReturn(page);
        try (var context = new AnnotationConfigApplicationContext(Config.class)) {
            var useCase = context.getBean(ListProductsUseCase.class);

            var first = useCase.listProducts(0, 20);
            var second = useCase.listProducts(0, 20);

            assertThat(second).isEqualTo(first);
            verify(Config.REPOSITORY, times(1)).findAll(0, 20);
        }
    }

    @Test
    void getProduct_whenSameIdTwice_thenRepositoryIsQueriedOnce() {
        when(Config.REPOSITORY.findById(1L)).thenReturn(Optional.of(LANTERN));
        try (var context = new AnnotationConfigApplicationContext(Config.class)) {
            var useCase = context.getBean(GetProductUseCase.class);

            useCase.getProduct(1L);
            useCase.getProduct(1L);

            verify(Config.REPOSITORY, times(1)).findById(1L);
        }
    }

    @Test
    void changePrice_whenCalled_thenNextReadsGoBackToRepository() {
        var cheap = new Product(2L, "Camping Lantern", "desc", new BigDecimal("10.00"), "p2.png");
        var updated = new Product(2L, "Camping Lantern", "desc", new BigDecimal("12.50"), "p2.png");
        when(Config.REPOSITORY.findById(2L)).thenReturn(Optional.of(cheap), Optional.of(updated));
        when(Config.REPOSITORY.updatePrice(2L, new BigDecimal("12.50"))).thenReturn(Optional.of(updated));
        try (var context = new AnnotationConfigApplicationContext(Config.class)) {
            var reads = context.getBean(GetProductUseCase.class);
            var prices = context.getBean(ChangeProductPriceUseCase.class);

            assertThat(reads.getProduct(2L).price()).isEqualByComparingTo("10.00");
            prices.changePrice(2L, new BigDecimal("12.50"));

            assertThat(reads.getProduct(2L).price()).isEqualByComparingTo("12.50");
            verify(Config.REPOSITORY, times(2)).findById(2L);
        }
    }

    @Test
    void changePrice_whenProductMissing_thenNotFound() {
        when(Config.REPOSITORY.updatePrice(404L, new BigDecimal("1.00"))).thenReturn(Optional.empty());
        try (var context = new AnnotationConfigApplicationContext(Config.class)) {
            var prices = context.getBean(ChangeProductPriceUseCase.class);

            org.assertj.core.api.Assertions.assertThatThrownBy(() -> prices.changePrice(404L, new BigDecimal("1.00")))
                    .isInstanceOf(com.eshop.catalog.domain.exception.ProductNotFoundException.class);
        }
    }

    @Test
    void errorHandler_whenCacheFails_thenDoesNotPropagate() {
        var broken = mock(Cache.class);
        when(broken.getName()).thenReturn("products");
        var handler = new CacheConfig().errorHandler();
        var failure = new IllegalStateException("cache caido");

        handler.handleCacheGetError(failure, broken, "1-5");
        handler.handleCachePutError(failure, broken, "1-5", null);
        handler.handleCacheEvictError(failure, broken, "1-5");
        handler.handleCacheClearError(failure, broken);

        verify(broken, times(4)).getName();
    }
}
