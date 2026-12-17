package com.eshop.bff.infrastructure.config;

import com.eshop.bff.application.usecase.CartQueriesService;
import com.eshop.bff.application.usecase.CatalogQueriesService;
import com.eshop.bff.application.usecase.OrderDetailService;
import com.eshop.bff.application.usecase.OrderQueriesService;
import com.eshop.bff.domain.port.in.OrderDetailQueries;
import com.eshop.bff.domain.port.in.CartQueries;
import com.eshop.bff.domain.port.in.CatalogQueries;
import com.eshop.bff.domain.port.in.OrderQueries;
import com.eshop.bff.domain.port.out.BasketClient;
import com.eshop.bff.domain.port.out.CatalogClient;
import com.eshop.bff.domain.port.out.OrderingClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Los casos de uso son clases planas (sin Spring en application/): aca se cablean con sus puertos y limites. */
@Configuration
class UseCaseConfig {

    @Bean
    CatalogQueries catalogQueries(CatalogClient catalog, BffProperties properties) {
        return new CatalogQueriesService(catalog, properties.catalogMaxConcurrency());
    }

    @Bean
    CartQueries cartQueries(BasketClient basket) {
        return new CartQueriesService(basket);
    }

    @Bean
    OrderDetailQueries orderDetailQueries(OrderQueries orders, CatalogQueries catalog) {
        return new OrderDetailService(orders, catalog);
    }

    @Bean
    OrderQueries orderQueries(OrderingClient ordering, BffProperties properties) {
        return new OrderQueriesService(ordering, properties.ordersPageSize());
    }
}
