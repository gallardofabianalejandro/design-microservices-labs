package com.eshop.ordering.api.rest;

import java.util.LinkedHashMap;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

/** Errores comunes a toda la API v1 (validacion, header faltante). Los de cada modulo los resuelve su propio handler. */
@RestControllerAdvice(annotations = ApiV1.class)
@Order(Ordered.LOWEST_PRECEDENCE)
public class ApiExceptionHandler {

    private final ProblemFactory problems;

    public ApiExceptionHandler(ProblemFactory problems) {
        this.problems = problems;
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ResponseEntity<ProblemDetail> missingHeader(MissingRequestHeaderException e) {
        return problems.problem(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Falta el header " + e.getHeaderName());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> bodyValidation(MethodArgumentNotValidException e) {
        var fieldErrors = new LinkedHashMap<String, String>();
        e.getBindingResult().getFieldErrors().forEach(error -> fieldErrors.putIfAbsent(error.getField(), String.valueOf(error.getDefaultMessage())));
        var response = problems.problem(HttpStatus.UNPROCESSABLE_CONTENT, "VALIDATION_ERROR", "Error de validación");
        var body = response.getBody();
        if (body != null) {
            body.setProperty("fieldErrors", fieldErrors);
        }
        return response;
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<ProblemDetail> parameterValidation(HandlerMethodValidationException e) {
        var fieldErrors = new LinkedHashMap<String, String>();
        e.getParameterValidationResults().forEach(result -> result.getResolvableErrors().forEach(error -> {
            var name = result.getMethodParameter().getParameterName();
            fieldErrors.putIfAbsent(name == null ? "parametro" : name, error.getDefaultMessage());
        }));
        var response = problems.problem(HttpStatus.UNPROCESSABLE_CONTENT, "VALIDATION_ERROR", "Error de validación");
        var body = response.getBody();
        if (body != null) {
            body.setProperty("fieldErrors", fieldErrors);
        }
        return response;
    }

    /** Reglas de entrada del dominio (largos, formato de email) que no atrapo la validacion del request. */
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ProblemDetail> domainValidation(IllegalArgumentException e) {
        return problems.problem(HttpStatus.UNPROCESSABLE_CONTENT, "VALIDATION_ERROR", e.getMessage());
    }
}
