package com.eshop.bff.infrastructure.config;

import com.eshop.bff.infrastructure.basket.BasketApi;
import com.eshop.bff.infrastructure.catalog.CatalogApi;
import com.eshop.bff.infrastructure.ordering.OrderingApi;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/** Un cliente declarativo por upstream, todos con los mismos timeouts cortos y sin cache. */
@Configuration
@EnableConfigurationProperties(BffProperties.class)
class UpstreamClientsConfig {

    @Bean
    CatalogApi catalogApi(RestClient.Builder builder, BffProperties properties) {
        return client(builder, properties, properties.catalogUrl(), CatalogApi.class);
    }

    @Bean
    BasketApi basketApi(RestClient.Builder builder, BffProperties properties) {
        return client(builder, properties, properties.basketUrl(), BasketApi.class);
    }

    @Bean
    OrderingApi orderingApi(RestClient.Builder builder, BffProperties properties) {
        return client(builder, properties, properties.orderingUrl(), OrderingApi.class);
    }

    private static <T> T client(RestClient.Builder builder, BffProperties properties, String baseUrl, Class<T> api) {
        var settings = HttpClientSettings.defaults()
                .withConnectTimeout(properties.connectTimeout())
                .withReadTimeout(properties.readTimeout());
        var restClient = builder.clone()
                .baseUrl(baseUrl)
                .requestFactory(ClientHttpRequestFactoryBuilder.detect().build(settings))
                .build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient)).build().createClient(api);
    }
}
