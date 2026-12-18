package com.eshop.basket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.eshop.basket.domain.port.in.ClearCartUseCase;
import com.eshop.basket.domain.port.in.GetCartUseCase;
import com.eshop.basket.domain.port.in.SetCartItemQuantityUseCase;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.DockerImageName;

/** RabbitMQ real: el evento de ordering vacia el carrito, un reenvio no lo repite y un mensaje venenoso termina en la cola de muertos. */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.messaging.broker=rabbit",
        "spring.rabbitmq.listener.simple.auto-startup=true",
        "spring.rabbitmq.listener.simple.retry.enabled=true",
        "spring.rabbitmq.listener.simple.retry.max-attempts=2",
        "spring.rabbitmq.listener.simple.retry.initial-interval=100ms",
        "spring.rabbitmq.listener.simple.default-requeue-rejected=false"})
@Import({TestcontainersConfig.class, FakeCatalogConfig.class, OrderPlacedRabbitIntegrationTest.RabbitConfig.class})
class OrderPlacedRabbitIntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class RabbitConfig {
        @Bean
        @ServiceConnection
        RabbitMQContainer rabbitContainer() {
            return new RabbitMQContainer(DockerImageName.parse("rabbitmq:4.0-alpine"));
        }
    }

    private static final String EXCHANGE = "orders.placed.v1";

    @Autowired SetCartItemQuantityUseCase setQuantity;
    @Autowired GetCartUseCase getCart;
    @Autowired RabbitTemplate rabbit;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean ClearCartUseCase clearCart;

    private void orderPlaced(String eventId, String user, long cartVersion) {
        send(eventId, "{\"orderId\":\"o-" + eventId + "\",\"userName\":\"" + user + "\",\"cartVersion\":" + cartVersion + "}");
    }

    private void send(String eventId, String body) {
        var props = new MessageProperties();
        props.setMessageId(eventId);
        props.setHeader("ce_id", eventId);
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        Message message = MessageBuilder.withBody(body.getBytes(StandardCharsets.UTF_8)).andProperties(props).build();
        rabbit.send(EXCHANGE, "", message);
    }

    @Test
    void orderPlaced_whenTheCartIsAtTheOrderedVersion_thenTheCartIsCleared() {
        var cart = setQuantity.setQuantity("rabbit-ana", 1L, 2, 0);

        orderPlaced("evt-a", "rabbit-ana", cart.version());

        await().atMost(Duration.ofSeconds(30)).until(() -> getCart.getCart("rabbit-ana").items().isEmpty());
    }

    @Test
    void orderPlaced_whenTheSameEventIsRedelivered_thenTheEffectRunsOnceAndTheInboxHasOneMark() {
        var cart = setQuantity.setQuantity("rabbit-beto", 1L, 1, 0);

        orderPlaced("evt-dup", "rabbit-beto", cart.version());
        orderPlaced("evt-dup", "rabbit-beto", cart.version());
        var marker = setQuantity.setQuantity("rabbit-cris", 2L, 1, 0);
        orderPlaced("evt-marker", "rabbit-cris", marker.version());

        await().atMost(Duration.ofSeconds(30)).until(() -> getCart.getCart("rabbit-cris").items().isEmpty());
        verify(clearCart, times(1)).clearCart(eq("rabbit-beto"), anyLong());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM inbox WHERE event_id = 'evt-dup'", Integer.class)).isEqualTo(1);
    }

    @Test
    void orderPlaced_whenThePayloadIsPoison_thenItGoesToTheDeadLetterQueueAndLeavesNoInboxMark() {
        send("evt-poison", "no es json");

        await().atMost(Duration.ofSeconds(30)).until(() -> rabbit.receive("basket.orders.placed.dlq") != null);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM inbox WHERE event_id = 'evt-poison'", Integer.class)).isZero();
    }
}
