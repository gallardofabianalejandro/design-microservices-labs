package com.eshop.ordering.infrastructure.messaging;

import org.springframework.amqp.core.FanoutExchange;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Con RabbitMQ como broker, el outbox publica OrderPlaced en un exchange fanout y cada servicio interesado se suscribe con
 * su propia cola. El publicador solo declara el exchange: sin ninguna cola enlazada el broker devuelve el mensaje (envio
 * mandatory) y el outbox lo reintenta, asi que no se pierde un evento que nadie recibio.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.infra.jms.rabbit.outbox.enabled", havingValue = "true")
class OrderEventsRabbitConfig {

    @Bean
    FanoutExchange ordersPlacedExchange() {
        return new FanoutExchange("orders.placed.v1", true, false);
    }
}
