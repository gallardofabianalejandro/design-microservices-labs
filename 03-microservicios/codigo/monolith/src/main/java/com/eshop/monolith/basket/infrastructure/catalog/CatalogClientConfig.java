package com.eshop.monolith.basket.infrastructure.catalog;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

@Configuration
@EnableConfigurationProperties(CatalogClientProperties.class)
class CatalogClientConfig {

    /** Parte del cliente de la plataforma: timeouts, traceparent y el token del usuario reenviado. */
    @Bean
    CatalogApi catalogApi(RestClient httpClient, CatalogClientProperties properties) {
        var client = httpClient.mutate().baseUrl(properties.url()).build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build().createClient(CatalogApi.class);
    }
}
