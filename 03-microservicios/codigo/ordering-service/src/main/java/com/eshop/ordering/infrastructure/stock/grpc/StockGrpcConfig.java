package com.eshop.ordering.infrastructure.stock.grpc;

import com.eshop.ordering.infrastructure.serviceauth.ServiceTokenInterceptor;
import com.nacionservicios.emv.grpc.client.GrpcTokenSupplier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Con transport=grpc el canal firma el mismo token de servicio (scope internal) que usa REST, uno nuevo por llamada. */
@Configuration
@ConditionalOnProperty(prefix = "app.clients.stock", name = "transport", havingValue = "grpc")
class StockGrpcConfig {

    @Bean
    GrpcTokenSupplier serviceTokenSupplier(ServiceTokenInterceptor serviceToken) {
        return serviceToken::token;
    }
}
