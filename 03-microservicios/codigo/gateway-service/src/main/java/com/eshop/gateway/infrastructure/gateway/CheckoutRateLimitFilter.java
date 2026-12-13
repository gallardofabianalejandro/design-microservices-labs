package com.eshop.gateway.infrastructure.gateway;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import java.security.Principal;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.servlet.function.HandlerFilterFunction;
import org.springframework.web.servlet.function.HandlerFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

/** Token bucket por usuario (claim sub, o IP si no hay principal); 429 con Retry-After al agotarse. */
final class CheckoutRateLimitFilter implements HandlerFilterFunction<ServerResponse, ServerResponse> {

    private static final int EVICTION_THRESHOLD = 10_000;

    private final long capacity;
    private final Duration period;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    CheckoutRateLimitFilter(long capacity, Duration period) {
        this.capacity = capacity;
        this.period = period;
    }

    @Override
    public ServerResponse filter(ServerRequest request, HandlerFunction<ServerResponse> next) throws Exception {
        var probe = bucketFor(keyOf(request)).tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            return next.handle(request);
        }
        long retryAfter = Math.max(1, Duration.ofNanos(probe.getNanosToWaitForRefill()).plusMillis(999).toSeconds());
        var problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.TOO_MANY_REQUESTS, "Demasiados pedidos de checkout, reintente luego");
        problem.setTitle("Too Many Requests");
        problem.setProperty("code", "RATE_LIMIT_EXCEEDED");
        return ServerResponse.status(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header("Retry-After", Long.toString(retryAfter))
                .body(problem);
    }

    private static String keyOf(ServerRequest request) {
        Principal principal = request.servletRequest().getUserPrincipal();
        return principal != null ? "user:" + principal.getName() : "ip:" + request.servletRequest().getRemoteAddr();
    }

    private Bucket bucketFor(String key) {
        if (buckets.size() > EVICTION_THRESHOLD) {
            buckets.values().removeIf(bucket -> bucket.getAvailableTokens() >= capacity);
        }
        return buckets.computeIfAbsent(key, k -> Bucket.builder()
                .addLimit(Bandwidth.builder().capacity(capacity).refillIntervally(capacity, period).build())
                .build());
    }
}
