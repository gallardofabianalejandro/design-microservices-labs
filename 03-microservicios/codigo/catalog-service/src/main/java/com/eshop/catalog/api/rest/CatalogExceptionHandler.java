package com.eshop.catalog.api.rest;
import com.nacionservicios.emv.errorhandling.web.ProblemFactory;
import com.nacionservicios.emv.errorhandling.web.ApiV1;

import com.eshop.catalog.domain.exception.ProductNotFoundException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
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

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> forbidden(AccessDeniedException e) {
        return problems.problem(HttpStatus.FORBIDDEN, "FORBIDDEN", "No tienes permiso para esta operacion");
    }

    @ExceptionHandler(ProductNotFoundException.class)
    ResponseEntity<ProblemDetail> productNotFound(ProductNotFoundException e) {
        return problems.problem(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", e.getMessage());
    }
}
