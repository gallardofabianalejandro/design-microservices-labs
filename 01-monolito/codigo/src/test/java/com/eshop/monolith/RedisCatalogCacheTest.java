package com.eshop.monolith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eshop.monolith.catalog.domain.port.in.ListProductsUseCase;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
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
@ActiveProfiles("test")
class RedisCatalogCacheTest {

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

    @DynamicPropertySource
    static void redis(DynamicPropertyRegistry registry) {
        registry.add("spring.cache.type", () -> "redis");
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        // Margen para el primer comando en maquinas lentas; produccion usa 500 ms.
        registry.add("spring.data.redis.timeout", () -> "5s");
    }

    @Autowired
    private ListProductsUseCase products;

    @Autowired
    private CacheManager cacheManager;

    @Test
    void listProducts_whenCalledTwice_thenSecondComesFromRedis() {
        var first = products.listProducts(0, 20);

        // La escritura en Redis puede terminar despues de que el caso de uso ya respondio.
        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(cacheManager.getCache("products").get("0-20", Object.class))
                        .isEqualTo(first));
        var second = products.listProducts(0, 20);

        assertThat(second).isEqualTo(first);
    }

    @Test
    void listProducts_whenRedisStops_thenStillAnswersFromDatabase() {
        products.listProducts(0, 5);
        var docker = REDIS.getDockerClient();
        docker.pauseContainerCmd(REDIS.getContainerId()).exec();
        try {
            assertThat(products.listProducts(0, 5).content()).isNotEmpty();
        } finally {
            docker.unpauseContainerCmd(REDIS.getContainerId()).exec();
        }
    }
}
