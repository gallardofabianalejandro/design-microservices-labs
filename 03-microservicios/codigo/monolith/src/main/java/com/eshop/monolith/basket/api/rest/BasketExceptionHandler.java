package com.eshop.monolith.basket.api.rest;

import com.eshop.monolith.basket.domain.exception.CartConcurrentModificationException;
import com.eshop.monolith.basket.domain.exception.CatalogUnavailableException;
import com.eshop.monolith.basket.domain.exception.ProductNotFoundException;
import com.eshop.monolith.basket.domain.exception.CartItemNotFoundException;
import com.eshop.monolith.basket.domain.exception.CartVersionMismatchException;
import com.eshop.monolith.shared.api.rest.ApiV1;
import com.eshop.monolith.shared.api.rest.ProblemFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Errores del carrito como Problem Details. */
@RestControllerAdvice(annotations = ApiV1.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class BasketExceptionHandler {

    private final ProblemFactory problems;

    public BasketExceptionHandler(ProblemFactory problems) {
        this.problems = problems;
    }

    @ExceptionHandler(CartVersionMismatchException.class)
    ResponseEntity<ProblemDetail> versionMismatch(CartVersionMismatchException e) {
        return problems.problem(HttpStatus.PRECONDITION_FAILED, "CART_VERSION_MISMATCH", e.getMessage());
    }

    @ExceptionHandler(CartConcurrentModificationException.class)
    ResponseEntity<ProblemDetail> concurrentModification(CartConcurrentModificationException e) {
        return problems.problem(HttpStatus.CONFLICT, "CART_CONCURRENT_MODIFICATION", e.getMessage());
    }

    @ExceptionHandler(PreconditionRequiredException.class)
    ResponseEntity<ProblemDetail> preconditionRequired(PreconditionRequiredException e) {
        return problems.problem(HttpStatus.PRECONDITION_REQUIRED, "IF_MATCH_REQUIRED", e.getMessage());
    }

    @ExceptionHandler(InvalidPreconditionException.class)
    ResponseEntity<ProblemDetail> invalidPrecondition(InvalidPreconditionException e) {
        return problems.problem(HttpStatus.BAD_REQUEST, "IF_MATCH_INVALID", e.getMessage());
    }

    @ExceptionHandler(CartItemNotFoundException.class)
    ResponseEntity<ProblemDetail> cartItemNotFound(CartItemNotFoundException e) {
        return problems.problem(HttpStatus.NOT_FOUND, "CART_ITEM_NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler(ProductNotFoundException.class)
    ResponseEntity<ProblemDetail> productNotFound(ProductNotFoundException e) {
        return problems.problem(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler(CatalogUnavailableException.class)
    ResponseEntity<ProblemDetail> catalogUnavailable(CatalogUnavailableException e) {
        return problems.withRetryAfter(problems.problem(HttpStatus.SERVICE_UNAVAILABLE, "CATALOG_UNAVAILABLE",
                "El catalogo no esta disponible; el carrito no puede validar el producto. Reintenta en unos segundos."));
    }
}
