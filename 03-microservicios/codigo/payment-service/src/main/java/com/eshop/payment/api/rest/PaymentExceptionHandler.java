package com.eshop.payment.api.rest;

import com.eshop.payment.domain.exception.IdempotencyKeyReusedException;
import com.eshop.payment.domain.exception.PaymentDeclinedException;
import com.eshop.payment.domain.exception.PaymentNotCapturableException;
import com.eshop.payment.domain.exception.PaymentNotFoundException;
import com.nacionservicios.emv.errorhandling.web.ApiV1;
import com.nacionservicios.emv.errorhandling.web.ProblemFactory;
import java.util.stream.Collectors;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Errores de cobros e idempotencia como Problem Details. */
@RestControllerAdvice(annotations = ApiV1.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class PaymentExceptionHandler {

    private final ProblemFactory problems;

    public PaymentExceptionHandler(ProblemFactory problems) {
        this.problems = problems;
    }

    @ExceptionHandler(PaymentDeclinedException.class)
    ResponseEntity<ProblemDetail> declined(PaymentDeclinedException e) {
        return problems.problem(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_DECLINED", e.getMessage());
    }

    @ExceptionHandler(PaymentNotFoundException.class)
    ResponseEntity<ProblemDetail> notFound(PaymentNotFoundException e) {
        return problems.problem(HttpStatus.NOT_FOUND, "PAYMENT_NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler(PaymentNotCapturableException.class)
    ResponseEntity<ProblemDetail> notCapturable(PaymentNotCapturableException e) {
        return problems.problem(HttpStatus.CONFLICT, "PAYMENT_NOT_CAPTURABLE", e.getMessage());
    }

    @ExceptionHandler(IdempotencyKeyReusedException.class)
    ResponseEntity<ProblemDetail> keyReused(IdempotencyKeyReusedException e) {
        return problems.problem(HttpStatus.UNPROCESSABLE_CONTENT, "IDEMPOTENCY_KEY_REUSED", e.getMessage());
    }

    @ExceptionHandler(InvalidIdempotencyKeyException.class)
    ResponseEntity<ProblemDetail> invalidKey(InvalidIdempotencyKeyException e) {
        return problems.problem(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_INVALID", e.getMessage());
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ResponseEntity<ProblemDetail> missingHeader(MissingRequestHeaderException e) {
        if (PaymentController.IDEMPOTENCY_KEY.equalsIgnoreCase(e.getHeaderName())) {
            return problems.problem(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_REQUIRED", "Falta el header Idempotency-Key");
        }
        return problems.problem(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Falta el header " + e.getHeaderName());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> invalidBody(MethodArgumentNotValidException e) {
        var fields = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return problems.problem(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Solicitud invalida: " + fields);
    }
}
