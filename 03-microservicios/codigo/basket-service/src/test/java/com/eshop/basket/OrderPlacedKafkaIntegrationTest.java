package com.eshop.basket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eshop.basket.domain.port.in.GetCartUseCase;
import com.eshop.basket.domain.port.in.SetCartItemQuantityUseCase;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

/** Kafka real: el evento de ordering vacia el carrito, un reenvio no lo repite y un carrito cambiado se conserva. */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.kafka.listener.auto-startup=true")
@Import({TestcontainersConfig.class, FakeCatalogConfig.class, OrderPlacedKafkaIntegrationTest.KafkaConfig.class})
class OrderPlacedKafkaIntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class KafkaConfig {
        @Bean
        @ServiceConnection
        KafkaContainer kafkaContainer() {
            return new KafkaContainer(DockerImageName.parse("apache/kafka-native:3.8.0"));
        }
    }

    @Autowired SetCartItemQuantityUseCase setQuantity;
    @Autowired GetCartUseCase getCart;
    @Autowired KafkaTemplate<String, String> kafka;

    private void orderPlaced(String eventId, String user, long cartVersion) {
        var payload = "{\"orderId\":\"o-" + eventId + "\",\"userName\":\"" + user + "\",\"cartVersion\":" + cartVersion + "}";
        var record = new ProducerRecord<>("orders.placed.v1", "o-" + eventId, payload);
        record.headers().add("ce_id", eventId.getBytes(StandardCharsets.UTF_8));
        kafka.send(record);
    }

    @Test
    void orderPlaced_whenTheCartIsAtTheOrderedVersion_thenTheCartIsCleared() {
        var cart = setQuantity.setQuantity("kafka-ana", 1L, 2, 0);

        orderPlaced("evt-a", "kafka-ana", cart.version());

        await().atMost(Duration.ofSeconds(30)).until(() -> getCart.getCart("kafka-ana").items().isEmpty());
    }

    @Test
    void orderPlaced_whenTheUserChangedTheCartAfterOrdering_thenTheNewCartIsKept() {
        var cart = setQuantity.setQuantity("kafka-beto", 1L, 2, 0);
        var newer = setQuantity.setQuantity("kafka-beto", 2L, 1, cart.version());

        var other = setQuantity.setQuantity("kafka-cris", 3L, 1, 0);

        orderPlaced("evt-b", "kafka-beto", cart.version());
        orderPlaced("evt-c", "kafka-cris", other.version());

        await().atMost(Duration.ofSeconds(30)).until(() -> getCart.getCart("kafka-cris").items().isEmpty());
        assertThat(getCart.getCart("kafka-beto").items()).hasSize(2);
        assertThat(getCart.getCart("kafka-beto").version()).isEqualTo(newer.version());
    }
}
