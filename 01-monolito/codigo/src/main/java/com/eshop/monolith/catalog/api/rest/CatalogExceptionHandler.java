package com.eshop.monolith.catalog.api.rest;

import com.eshop.monolith.catalog.domain.exception.ProductNotFoundException;
import com.eshop.monolith.shared.api.rest.ApiV1;
import com.eshop.monolith.shared.api.rest.ProblemFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Errores del catalogo como Problem Details. */
@RestControllerAdvice(annotations = ApiV1.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CatalogExceptionHandler {

    private final ProblemFactory problems;

    public CatalogExceptionHandler(ProblemFactory problems) {
        this.problems = problems;
    }

    @ExceptionHandler(ProductNotFoundException.class)
    ResponseEntity<ProblemDetail> productNotFound(ProductNotFoundException e) {
        return problems.problem(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", e.getMessage());
    }
}
