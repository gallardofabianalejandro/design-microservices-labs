package com.eshop.catalog.infrastructure.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Suscripcion de catalog al exchange fanout de pedidos: cola propia y cola de muertos (ver la de basket-service). */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.messaging.broker", havingValue = "rabbit")
class OrderEventsRabbitConfig {

    static final String EXCHANGE = "orders.placed.v1";
    static final String QUEUE = "catalog.orders.placed";
    static final String DEAD_LETTER_QUEUE = QUEUE + ".dlq";

    @Bean
    FanoutExchange ordersPlacedExchange() {
        return new FanoutExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue catalogOrdersQueue() {
        return QueueBuilder.durable(QUEUE)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    Queue catalogOrdersDeadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    Binding catalogOrdersBinding(Queue catalogOrdersQueue, FanoutExchange ordersPlacedExchange) {
        return BindingBuilder.bind(catalogOrdersQueue).to(ordersPlacedExchange);
    }
}
