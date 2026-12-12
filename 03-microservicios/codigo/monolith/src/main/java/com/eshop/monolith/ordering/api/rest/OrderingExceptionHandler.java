package com.eshop.monolith.ordering.api.rest;

import com.eshop.monolith.ordering.domain.exception.CartUnavailableException;
import com.eshop.monolith.ordering.domain.exception.EmptyCartException;
import com.eshop.monolith.ordering.domain.exception.IdempotencyKeyInProgressException;
import com.eshop.monolith.ordering.domain.exception.IdempotencyKeyReusedException;
import com.eshop.monolith.ordering.domain.exception.OrderNotFoundException;
import org.springframework.web.bind.MissingRequestHeaderException;
import com.eshop.monolith.shared.api.rest.ApiV1;
import com.eshop.monolith.shared.api.rest.ProblemFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Errores de pedidos e idempotencia como Problem Details. */
@RestControllerAdvice(annotations = ApiV1.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class OrderingExceptionHandler {

    private final ProblemFactory problems;

    public OrderingExceptionHandler(ProblemFactory problems) {
        this.problems = problems;
    }

    @ExceptionHandler(OrderNotFoundException.class)
    ResponseEntity<ProblemDetail> orderNotFound(OrderNotFoundException e) {
        return problems.problem(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler(CartUnavailableException.class)
    ResponseEntity<ProblemDetail> cartUnavailable(CartUnavailableException e) {
        return problems.withRetryAfter(problems.problem(HttpStatus.SERVICE_UNAVAILABLE, "BASKET_UNAVAILABLE",
                "El carrito no esta disponible; no se pudo confirmar el pedido. Reintenta con la misma Idempotency-Key."));
    }

    @ExceptionHandler(EmptyCartException.class)
    ResponseEntity<ProblemDetail> emptyCart(EmptyCartException e) {
        return problems.problem(HttpStatus.UNPROCESSABLE_CONTENT, "EMPTY_CART", e.getMessage());
    }

    @ExceptionHandler(IdempotencyKeyReusedException.class)
    ResponseEntity<ProblemDetail> keyReused(IdempotencyKeyReusedException e) {
        return problems.problem(HttpStatus.UNPROCESSABLE_CONTENT, "IDEMPOTENCY_KEY_REUSED", e.getMessage());
    }

    @ExceptionHandler(InvalidIdempotencyKeyException.class)
    ResponseEntity<ProblemDetail> invalidKey(InvalidIdempotencyKeyException e) {
        return problems.problem(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_INVALID", e.getMessage());
    }

    @ExceptionHandler(IdempotencyKeyInProgressException.class)
    ResponseEntity<ProblemDetail> keyInProgress(IdempotencyKeyInProgressException e) {
        return problems.withRetryAfter(problems.problem(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_CONFLICT", e.getMessage()));
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ResponseEntity<ProblemDetail> missingHeader(MissingRequestHeaderException e) {
        if (OrderController.IDEMPOTENCY_KEY.equalsIgnoreCase(e.getHeaderName())) {
            return problems.problem(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_REQUIRED", "Falta el header Idempotency-Key (UUID)");
        }
        return problems.problem(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Falta el header " + e.getHeaderName());
    }
}
