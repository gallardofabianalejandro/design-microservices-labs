package com.eshop.monolith.api.rest;

import com.eshop.monolith.domain.exception.CartConcurrentModificationException;
import com.eshop.monolith.domain.exception.CartItemNotFoundException;
import com.eshop.monolith.domain.exception.CartVersionMismatchException;
import com.eshop.monolith.domain.exception.EmptyCartException;
import com.eshop.monolith.domain.exception.IdempotencyKeyInProgressException;
import com.eshop.monolith.domain.exception.IdempotencyKeyReusedException;
import com.eshop.monolith.domain.exception.OrderNotFoundException;
import com.eshop.monolith.domain.exception.ProductNotFoundException;
import com.nacionservicios.emv.errorhandling.autoconfigure.ErrorHandlingProperties;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

/**
 * Errores de la API v1 como Problem Details (RFC 9457) con la misma forma que el starter de errores: errorCode,
 * timestamp y, en validacion, fieldErrors. Los codigos de dominio son estables y los consume el front.
 */
@RestControllerAdvice(assignableTypes = {ProductController.class, CartController.class, OrderController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiExceptionHandler {

    private final ObjectProvider<ErrorHandlingProperties> properties;

    public ApiExceptionHandler(ObjectProvider<ErrorHandlingProperties> properties) {
        this.properties = properties;
    }

    @ExceptionHandler(CartVersionMismatchException.class)
    ResponseEntity<ProblemDetail> versionMismatch(CartVersionMismatchException e) {
        return problem(HttpStatus.PRECONDITION_FAILED, "CART_VERSION_MISMATCH", e.getMessage());
    }

    @ExceptionHandler(CartConcurrentModificationException.class)
    ResponseEntity<ProblemDetail> concurrentModification(CartConcurrentModificationException e) {
        return problem(HttpStatus.CONFLICT, "CART_CONCURRENT_MODIFICATION", e.getMessage());
    }

    @ExceptionHandler(PreconditionRequiredException.class)
    ResponseEntity<ProblemDetail> preconditionRequired(PreconditionRequiredException e) {
        return problem(HttpStatus.PRECONDITION_REQUIRED, "IF_MATCH_REQUIRED", e.getMessage());
    }

    @ExceptionHandler(InvalidPreconditionException.class)
    ResponseEntity<ProblemDetail> invalidPrecondition(InvalidPreconditionException e) {
        return problem(HttpStatus.BAD_REQUEST, "IF_MATCH_INVALID", e.getMessage());
    }

    @ExceptionHandler(CartItemNotFoundException.class)
    ResponseEntity<ProblemDetail> cartItemNotFound(CartItemNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "CART_ITEM_NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler(ProductNotFoundException.class)
    ResponseEntity<ProblemDetail> productNotFound(ProductNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler(OrderNotFoundException.class)
    ResponseEntity<ProblemDetail> orderNotFound(OrderNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler(EmptyCartException.class)
    ResponseEntity<ProblemDetail> emptyCart(EmptyCartException e) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "EMPTY_CART", e.getMessage());
    }

    @ExceptionHandler(IdempotencyKeyReusedException.class)
    ResponseEntity<ProblemDetail> keyReused(IdempotencyKeyReusedException e) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "IDEMPOTENCY_KEY_REUSED", e.getMessage());
    }

    @ExceptionHandler(IdempotencyKeyInProgressException.class)
    ResponseEntity<ProblemDetail> keyInProgress(IdempotencyKeyInProgressException e) {
        return withRetryAfter(problem(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_CONFLICT", e.getMessage()));
    }

    @ExceptionHandler(InvalidIdempotencyKeyException.class)
    ResponseEntity<ProblemDetail> invalidKey(InvalidIdempotencyKeyException e) {
        return problem(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_INVALID", e.getMessage());
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ResponseEntity<ProblemDetail> missingHeader(MissingRequestHeaderException e) {
        if (OrderController.IDEMPOTENCY_KEY.equalsIgnoreCase(e.getHeaderName())) {
            return problem(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_REQUIRED", "Falta el header Idempotency-Key (UUID)");
        }
        return problem(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Falta el header " + e.getHeaderName());
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<ProblemDetail> parameterValidation(HandlerMethodValidationException e) {
        var fieldErrors = new LinkedHashMap<String, String>();
        e.getParameterValidationResults().forEach(result -> result.getResolvableErrors().forEach(error -> {
            var name = result.getMethodParameter().getParameterName();
            fieldErrors.putIfAbsent(name == null ? "parametro" : name, error.getDefaultMessage());
        }));
        var response = problem(HttpStatus.UNPROCESSABLE_CONTENT, "VALIDATION_ERROR", "Error de validación");
        var body = response.getBody();
        if (body != null) {
            body.setProperty("fieldErrors", fieldErrors);
        }
        return response;
    }

    /** Reglas de entrada del dominio (largos, formato de email) que no atrapo la validacion del request. */
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ProblemDetail> domainValidation(IllegalArgumentException e) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "VALIDATION_ERROR", e.getMessage());
    }

    private static ResponseEntity<ProblemDetail> withRetryAfter(ResponseEntity<ProblemDetail> response) {
        return ResponseEntity.status(response.getStatusCode())
                .header(HttpHeaders.RETRY_AFTER, "1")
                .contentType(org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON)
                .body(response.getBody());
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, String errorCode, @Nullable String detail) {
        var body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setProperty("timestamp", Instant.now());
        var config = properties.getIfAvailable();
        if (config == null || config.exposeErrorCodes()) {
            if (config != null) {
                body.setType(URI.create(config.buildErrorTypeUri(errorCode)));
            }
            body.setProperty("errorCode", errorCode);
        }
        return ResponseEntity.status(status)
                .contentType(org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON)
                .body(body);
    }
}
