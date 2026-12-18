package com.eshop.basket.infrastructure.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Publish/subscribe con RabbitMQ: ordering publica en un exchange fanout y cada servicio suscripto tiene su propia cola
 * durable, asi que ninguno le quita mensajes al otro. Lo que falla tras los reintentos va a la cola de muertos, por la
 * cola por defecto de RabbitMQ (exchange vacio).
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.messaging.broker", havingValue = "rabbit")
class OrderEventsRabbitConfig {

    static final String EXCHANGE = "orders.placed.v1";
    static final String QUEUE = "basket.orders.placed";
    static final String DEAD_LETTER_QUEUE = QUEUE + ".dlq";

    @Bean
    FanoutExchange ordersPlacedExchange() {
        return new FanoutExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue basketOrdersQueue() {
        return QueueBuilder.durable(QUEUE)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    Queue basketOrdersDeadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    Binding basketOrdersBinding(Queue basketOrdersQueue, FanoutExchange ordersPlacedExchange) {
        return BindingBuilder.bind(basketOrdersQueue).to(ordersPlacedExchange);
    }
}
