package com.eshop.stock.api.rest;

import com.eshop.stock.domain.exception.IdempotencyKeyReusedException;
import com.eshop.stock.domain.exception.OutOfStockException;
import com.eshop.stock.domain.exception.StockItemNotFoundException;
import com.nacionservicios.emv.errorhandling.web.ApiV1;
import com.nacionservicios.emv.errorhandling.web.ProblemFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Errores de stock e idempotencia como Problem Details. */
@RestControllerAdvice(annotations = ApiV1.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class StockExceptionHandler {

    private final ProblemFactory problems;

    public StockExceptionHandler(ProblemFactory problems) {
        this.problems = problems;
    }

    @ExceptionHandler(OutOfStockException.class)
    ResponseEntity<ProblemDetail> outOfStock(OutOfStockException e) {
        return problems.problem(HttpStatus.CONFLICT, "OUT_OF_STOCK", e.getMessage());
    }

    @ExceptionHandler(IdempotencyKeyReusedException.class)
    ResponseEntity<ProblemDetail> keyReused(IdempotencyKeyReusedException e) {
        return problems.problem(HttpStatus.UNPROCESSABLE_CONTENT, "IDEMPOTENCY_KEY_REUSED", e.getMessage());
    }

    @ExceptionHandler(StockItemNotFoundException.class)
    ResponseEntity<ProblemDetail> notFound(StockItemNotFoundException e) {
        return problems.problem(HttpStatus.NOT_FOUND, "STOCK_ITEM_NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ResponseEntity<ProblemDetail> missingHeader(MissingRequestHeaderException e) {
        if (StockController.IDEMPOTENCY_KEY.equalsIgnoreCase(e.getHeaderName())) {
            return problems.problem(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_REQUIRED", "Falta el header Idempotency-Key");
        }
        return problems.problem(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Falta el header " + e.getHeaderName());
    }
}
