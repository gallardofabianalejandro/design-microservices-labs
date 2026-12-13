package com.eshop.ordering.infrastructure.serviceauth;

import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ServiceAuthProperties.class)
class ServiceAuthConfig {

    @Bean
    ServiceTokenInterceptor serviceTokenInterceptor(ServiceAuthProperties props) {
        return new ServiceTokenInterceptor(props, Clock.systemUTC());
    }
}
