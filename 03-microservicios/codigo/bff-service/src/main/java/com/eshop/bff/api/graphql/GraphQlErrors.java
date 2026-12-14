package com.eshop.bff.api.graphql;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.graphql.execution.ErrorType;

/** Errores del BFF con {@code extensions.code} estable para que el cliente decida sin parsear el mensaje. */
final class GraphQlErrors {

    static final String UPSTREAM_UNAVAILABLE = "UPSTREAM_UNAVAILABLE";
    static final String BAD_REQUEST = "BAD_REQUEST";

    private GraphQlErrors() {
    }

    static GraphQLError upstreamUnavailable(String upstream, DataFetchingEnvironment env) {
        return GraphqlErrorBuilder.newError(env)
                .errorType(ErrorType.INTERNAL_ERROR)
                .message("Servicio no disponible: " + upstream)
                .extensions(extensions(UPSTREAM_UNAVAILABLE, upstream))
                .build();
    }

    /** Sin env: el error de un item dentro de un lote no tiene un campo unico asociado. */
    static GraphQLError upstreamUnavailable(String upstream, Map<String, Object> detail) {
        var extensions = extensions(UPSTREAM_UNAVAILABLE, upstream);
        extensions.putAll(detail);
        return GraphqlErrorBuilder.newError()
                .errorType(ErrorType.INTERNAL_ERROR)
                .message("Servicio no disponible: " + upstream)
                .extensions(extensions)
                .build();
    }

    static GraphQLError badRequest(String message, DataFetchingEnvironment env) {
        return GraphqlErrorBuilder.newError(env)
                .errorType(ErrorType.BAD_REQUEST)
                .message(message)
                .extensions(Map.of("code", BAD_REQUEST))
                .build();
    }

    private static Map<String, Object> extensions(String code, String upstream) {
        var map = new LinkedHashMap<String, Object>();
        map.put("code", code);
        map.put("upstream", upstream);
        return map;
    }
}
