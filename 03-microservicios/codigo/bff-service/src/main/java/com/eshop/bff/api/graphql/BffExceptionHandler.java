package com.eshop.bff.api.graphql;

import com.eshop.bff.domain.exception.InvalidQueryArgumentException;
import com.eshop.bff.domain.exception.UpstreamUnavailableException;
import graphql.GraphQLError;
import graphql.schema.DataFetchingEnvironment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.graphql.data.method.annotation.GraphQlExceptionHandler;
import org.springframework.web.bind.annotation.ControllerAdvice;

@ControllerAdvice
class BffExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(BffExceptionHandler.class);

    @GraphQlExceptionHandler
    GraphQLError upstreamUnavailable(UpstreamUnavailableException e, DataFetchingEnvironment env) {
        LOG.warn("Upstream {} no disponible para el campo {}", e.upstream(), env.getExecutionStepInfo().getPath(), e);
        return GraphQlErrors.upstreamUnavailable(e.upstream(), env);
    }

    @GraphQlExceptionHandler
    GraphQLError invalidArgument(InvalidQueryArgumentException e, DataFetchingEnvironment env) {
        return GraphQlErrors.badRequest(String.valueOf(e.getMessage()), env);
    }
}
