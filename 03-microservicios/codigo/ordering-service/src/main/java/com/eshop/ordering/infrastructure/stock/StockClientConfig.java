package com.eshop.ordering.infrastructure.stock;

import com.eshop.ordering.infrastructure.serviceauth.ServiceTokenInterceptor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

@Configuration
@EnableConfigurationProperties(StockClientProperties.class)
class StockClientConfig {

    @Bean
    StockApi stockApi(RestClient httpClient, StockClientProperties properties, ServiceTokenInterceptor serviceToken) {
        var client = httpClient.mutate().baseUrl(properties.url()).requestInterceptor(serviceToken).build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build().createClient(StockApi.class);
    }
}
