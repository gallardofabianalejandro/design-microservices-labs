package com.eshop.monolith.catalog.infrastructure.config;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Configuration;

/**
 * Activa el cache y lo vuelve opcional: si Redis no responde (el Key Value gratis de Render se reinicia y pierde todo),
 * el error se registra y la lectura sigue contra la base. El cache acelera, no puede tumbar la API.
 */
@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {

    private static final Logger LOG = LoggerFactory.getLogger(CacheConfig.class);

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException e, Cache cache, Object key) {
                LOG.warn("Cache '{}' no disponible al leer; se consulta la base: {}", cache.getName(), e.toString());
            }

            @Override
            public void handleCachePutError(RuntimeException e, Cache cache, Object key, @Nullable Object value) {
                LOG.warn("Cache '{}' no disponible al escribir: {}", cache.getName(), e.toString());
            }

            @Override
            public void handleCacheEvictError(RuntimeException e, Cache cache, Object key) {
                LOG.warn("Cache '{}' no disponible al invalidar: {}", cache.getName(), e.toString());
            }

            @Override
            public void handleCacheClearError(RuntimeException e, Cache cache) {
                LOG.warn("Cache '{}' no disponible al limpiar: {}", cache.getName(), e.toString());
            }
        };
    }
}
