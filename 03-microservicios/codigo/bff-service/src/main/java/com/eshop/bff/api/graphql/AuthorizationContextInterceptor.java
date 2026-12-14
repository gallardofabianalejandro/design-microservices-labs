package com.eshop.bff.api.graphql;

import com.eshop.bff.domain.model.UserCredentials;
import java.util.Map;
import org.springframework.graphql.server.WebGraphQlInterceptor;
import org.springframework.graphql.server.WebGraphQlRequest;
import org.springframework.graphql.server.WebGraphQlResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/** Deja el Authorization entrante en el contexto GraphQL: asi viaja a cualquier hilo que resuelva un campo. */
@Component
class AuthorizationContextInterceptor implements WebGraphQlInterceptor {

    static final String CREDENTIALS = "credentials";

    @Override
    public Mono<WebGraphQlResponse> intercept(WebGraphQlRequest request, Chain chain) {
        var authorization = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization != null && !authorization.isBlank()) {
            var credentials = new UserCredentials(authorization);
            request.configureExecutionInput((input, builder) ->
                    builder.graphQLContext(Map.of(CREDENTIALS, credentials)).build());
        }
        return chain.next(request);
    }
}
