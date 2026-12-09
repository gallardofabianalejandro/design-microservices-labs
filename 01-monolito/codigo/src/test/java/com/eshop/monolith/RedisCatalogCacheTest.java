package com.eshop.monolith;

import static org.assertj.core.api.Assertions.assertThat;

import com.eshop.monolith.catalog.domain.port.in.ListProductsUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/** Cache del catalogo contra Redis real: la pagina queda guardada en Redis y se recupera igual. */
@Testcontainers
@SpringBootTest
@Import(TestcontainersConfig.class)
class RedisCatalogCacheTest {

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

    @DynamicPropertySource
    static void redis(DynamicPropertyRegistry registry) {
        registry.add("spring.cache.type", () -> "redis");
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired
    private ListProductsUseCase products;

    @Autowired
    private CacheManager cacheManager;

    @Test
    void listProducts_whenCalledTwice_thenSecondComesFromRedis() {
        var first = products.listProducts(0, 20);

        var cached = cacheManager.getCache("products").get("0-20", Object.class);
        var second = products.listProducts(0, 20);

        assertThat(cached).isEqualTo(first);
        assertThat(second).isEqualTo(first);
    }

    @Test
    void listProducts_whenRedisStops_thenStillAnswersFromDatabase() {
        products.listProducts(0, 5);
        REDIS.stop();

        assertThat(products.listProducts(0, 5).content()).isNotEmpty();
    }
}
