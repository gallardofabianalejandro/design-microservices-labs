package com.eshop.ordering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eshop.ordering.domain.model.CartSnapshot;
import com.eshop.ordering.domain.model.Order;
import com.eshop.ordering.domain.model.OrderLine;
import com.eshop.ordering.domain.model.ShippingAddress;
import com.eshop.ordering.domain.port.out.OrderEvents;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.json.JsonMapper;

/** RabbitMQ real: con el broker elegido, OrderPlaced sale por el outbox a un exchange fanout y lo recibe cada cola suscripta. */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.messaging.broker=rabbit",
        "app.infra.kafka.outbox.enabled=false",
        "app.infra.jms.rabbit.enabled=true",
        "app.infra.jms.rabbit.outbox.enabled=true",
        "spring.rabbitmq.publisher-confirm-type=correlated",
        "spring.rabbitmq.publisher-returns=true",
        "spring.rabbitmq.template.mandatory=true",
        "app.infra.outbox.poll-interval=200ms"})
@Import({TestcontainersConfig.class, FakeCartConfig.class, FakeServicesConfig.class, OrderEventsRabbitIntegrationTest.RabbitConfig.class})
class OrderEventsRabbitIntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class RabbitConfig {
        @Bean
        @ServiceConnection
        RabbitMQContainer rabbitContainer() {
            return new RabbitMQContainer(DockerImageName.parse("rabbitmq:4.0-alpine"));
        }
    }

    @Autowired OrderEvents events;
    @Autowired PlatformTransactionManager txm;
    @Autowired RabbitAdmin admin;
    @Autowired RabbitTemplate rabbit;
    @Autowired FanoutExchange ordersPlacedExchange;

    private void subscribe(String queue) {
        admin.declareQueue(new Queue(queue, true));
        Binding binding = BindingBuilder.bind(new Queue(queue)).to(ordersPlacedExchange);
        admin.declareBinding(binding);
    }

    private Order order() {
        var line = new OrderLine(1L, "Camping Lantern", new BigDecimal("19.99"), "Blue", 2);
        return Order.place("swn", new CartSnapshot(List.of(line), 4), new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1"));
    }

    @Test
    void orderPlaced_whenTwoServicesAreSubscribed_thenEachQueueGetsTheEventWithItsCloudEventId() {
        subscribe("probe.a");
        subscribe("probe.b");
        var order = order();

        new TransactionTemplate(txm).executeWithoutResult(s -> events.orderPlaced(order, 4));

        for (String queue : List.of("probe.a", "probe.b")) {
            var received = new AtomicReference<Message>();
            await().atMost(Duration.ofSeconds(30)).until(() -> {
                received.set(rabbit.receive(queue));
                return received.get() != null;
            });
            var message = received.get();
            var body = JsonMapper.builder().build().readTree(message.getBody());
            assertThat(body.get("orderId").asString()).isEqualTo(order.id().toString());
            assertThat(body.get("cartVersion").asLong()).isEqualTo(4);
            assertThat((Object) message.getMessageProperties().getHeader("ce_id")).isNotNull();
            assertThat((Object) message.getMessageProperties().getHeader("ce_type")).isEqualTo("com.eshop.ordering.order.placed.v1");
        }
    }
}
