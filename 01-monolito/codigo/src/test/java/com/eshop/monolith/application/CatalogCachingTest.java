package com.eshop.monolith.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.eshop.monolith.catalog.application.usecase.CatalogUseCaseImpl;
import com.eshop.monolith.catalog.domain.model.Product;
import com.eshop.monolith.catalog.domain.port.in.ListProductsUseCase;
import com.eshop.monolith.catalog.domain.port.out.ProductRepository;
import com.eshop.monolith.catalog.infrastructure.config.CacheConfig;
import com.eshop.monolith.shared.domain.model.Paged;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** El listado se cachea en la capa application: la segunda lectura con la misma pagina no toca la base. */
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
            return new ConcurrentMapCacheManager("products");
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
    void listProducts_whenCacheFails_thenStillAnswersFromRepository() {
        var page = new Paged<>(List.of(LANTERN), 1, 5, 6);
        when(Config.REPOSITORY.findAll(1, 5)).thenReturn(page);
        try (var context = new AnnotationConfigApplicationContext(Config.class)) {
            var broken = mock(Cache.class);
            when(broken.getName()).thenReturn("products");
            when(broken.get(org.mockito.ArgumentMatchers.any(Object.class))).thenThrow(new IllegalStateException("redis caido"));
            // El manejador es el que decide: una falla de lectura no se propaga.
            new CacheConfig().errorHandler().handleCacheGetError(new IllegalStateException("redis caido"), broken, "1-5");

            assertThat(context.getBean(ListProductsUseCase.class).listProducts(1, 5)).isEqualTo(page);
        }
    }
}
