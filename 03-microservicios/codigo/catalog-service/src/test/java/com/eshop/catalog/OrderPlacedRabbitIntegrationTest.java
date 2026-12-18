package com.eshop.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eshop.catalog.domain.port.in.GetTopSoldUseCase;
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
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.DockerImageName;

/** RabbitMQ real: cada pedido suma al ranking, un reenvio no cuenta dos veces y un mensaje venenoso termina en la cola de muertos. */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.messaging.broker=rabbit",
        "spring.rabbitmq.listener.simple.auto-startup=true",
        "spring.rabbitmq.listener.simple.retry.enabled=true",
        "spring.rabbitmq.listener.simple.retry.max-attempts=2",
        "spring.rabbitmq.listener.simple.retry.initial-interval=100ms",
        "spring.rabbitmq.listener.simple.default-requeue-rejected=false"})
@Import({TestcontainersConfig.class, OrderPlacedRabbitIntegrationTest.RabbitConfig.class})
class OrderPlacedRabbitIntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class RabbitConfig {
        @Bean
        @ServiceConnection
        RabbitMQContainer rabbitContainer() {
            return new RabbitMQContainer(DockerImageName.parse("rabbitmq:4.0-alpine"));
        }
    }

    @Autowired RabbitTemplate rabbit;
    @Autowired GetTopSoldUseCase topSold;
    @Autowired JdbcTemplate jdbc;

    private void send(String eventId, String body) {
        var props = new MessageProperties();
        props.setMessageId(eventId);
        props.setHeader("ce_id", eventId);
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        Message message = MessageBuilder.withBody(body.getBytes(StandardCharsets.UTF_8)).andProperties(props).build();
        rabbit.send("orders.placed.v1", "", message);
    }

    private static String order(String id, String items) {
        return "{\"orderId\":\"" + id + "\",\"userName\":\"u\",\"cartVersion\":1,\"total\":\"1\",\"items\":[" + items + "]}";
    }

    private long unitsOf(long productId) {
        return topSold.topSold(20).stream().filter(s -> s.product().id() == productId).mapToLong(s -> s.units()).findFirst().orElse(0);
    }

    @Test
    void orderPlaced_whenAnOrderArrives_thenItsUnitsAreAddedToTheRanking() {
        send("evt-1", order("o-1", "{\"productId\":2,\"name\":\"x\",\"quantity\":3,\"unitPrice\":\"1\"},"
                + "{\"productId\":4,\"name\":\"y\",\"quantity\":1,\"unitPrice\":\"1\"}"));

        await().atMost(Duration.ofSeconds(30)).until(() -> unitsOf(2) == 3 && unitsOf(4) == 1);
    }

    @Test
    void orderPlaced_whenTheSameEventIsRedelivered_thenItCountsOnce() {
        var body = order("o-2", "{\"productId\":6,\"name\":\"z\",\"quantity\":5,\"unitPrice\":\"1\"}");
        send("evt-dup", body);
        send("evt-dup", body);
        send("evt-after", order("o-3", "{\"productId\":7,\"name\":\"w\",\"quantity\":1,\"unitPrice\":\"1\"}"));

        await().atMost(Duration.ofSeconds(30)).until(() -> unitsOf(7) == 1);
        assertThat(unitsOf(6)).isEqualTo(5);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM inbox WHERE event_id = 'evt-dup'", Integer.class)).isEqualTo(1);
    }

    @Test
    void orderPlaced_whenThePayloadIsPoison_thenItGoesToTheDeadLetterQueueAndLeavesNoInboxMark() {
        send("evt-poison", "no es json");

        await().atMost(Duration.ofSeconds(30)).until(() -> rabbit.receive("catalog.orders.placed.dlq") != null);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM inbox WHERE event_id = 'evt-poison'", Integer.class)).isZero();
    }

    @Test
    void orderPlaced_whenALineHasANonPositiveQuantity_thenTheWholeEventIsRejectedAndNothingIsCounted() {
        send("evt-bad", order("o-4", "{\"productId\":8,\"name\":\"a\",\"quantity\":2,\"unitPrice\":\"1\"},"
                + "{\"productId\":9,\"name\":\"b\",\"quantity\":0,\"unitPrice\":\"1\"}"));

        await().atMost(Duration.ofSeconds(30)).until(() -> rabbit.receive("catalog.orders.placed.dlq") != null);
        assertThat(unitsOf(8)).isZero();
    }
}
