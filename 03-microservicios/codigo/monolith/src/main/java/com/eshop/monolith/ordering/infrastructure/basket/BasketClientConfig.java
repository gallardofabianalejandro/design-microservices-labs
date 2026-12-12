package com.eshop.monolith.ordering.infrastructure.basket;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

@Configuration
@EnableConfigurationProperties(BasketClientProperties.class)
class BasketClientConfig {

    /** Parte del cliente de la plataforma: timeouts, traceparent y el token del usuario reenviado. */
    @Bean
    BasketApi basketApi(RestClient httpClient, BasketClientProperties properties) {
        var client = httpClient.mutate().baseUrl(properties.url()).build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build().createClient(BasketApi.class);
    }
}
