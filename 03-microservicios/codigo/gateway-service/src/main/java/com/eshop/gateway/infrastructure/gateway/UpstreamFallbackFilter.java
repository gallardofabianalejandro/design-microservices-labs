package com.eshop.gateway.infrastructure.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.servlet.function.HandlerFilterFunction;
import org.springframework.web.servlet.function.HandlerFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

/** Convierte cualquier falla del upstream (caido, timeout, circuito abierto) en 503 problem+json. */
final class UpstreamFallbackFilter implements HandlerFilterFunction<ServerResponse, ServerResponse> {

    private final String upstream;
    private final long retryAfterSeconds;

    UpstreamFallbackFilter(String upstream, long retryAfterSeconds) {
        this.upstream = upstream;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    @Override
    public ServerResponse filter(ServerRequest request, HandlerFunction<ServerResponse> next) throws Exception {
        try {
            return next.handle(request);
        } catch (Exception e) {
            var problem = ProblemDetail.forStatusAndDetail(
                    HttpStatus.SERVICE_UNAVAILABLE, "El servicio " + upstream + " no esta disponible");
            problem.setTitle("Service Unavailable");
            problem.setProperty("code", "UPSTREAM_UNAVAILABLE");
            return ServerResponse.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .header("Retry-After", Long.toString(retryAfterSeconds))
                    .header("X-Upstream", upstream)
                    .body(problem);
        }
    }
}
