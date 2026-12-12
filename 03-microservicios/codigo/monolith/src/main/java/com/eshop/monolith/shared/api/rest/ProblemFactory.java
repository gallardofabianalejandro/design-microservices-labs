package com.eshop.monolith.shared.api.rest;

import com.nacionservicios.emv.errorhandling.autoconfigure.ErrorHandlingProperties;
import java.net.URI;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/**
 * Arma los Problem Details (RFC 9457) de la API v1 con la forma del starter de errores: errorCode y timestamp. Cada
 * modulo tiene su handler para sus excepciones y usa esta fabrica para que todos respondan igual.
 */
@Component
public class ProblemFactory {

    private final ObjectProvider<ErrorHandlingProperties> properties;

    public ProblemFactory(ObjectProvider<ErrorHandlingProperties> properties) {
        this.properties = properties;
    }

    public ResponseEntity<ProblemDetail> problem(HttpStatus status, String errorCode, @Nullable String detail) {
        var body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setProperty("timestamp", Instant.now());
        var config = properties.getIfAvailable();
        if (config == null || config.exposeErrorCodes()) {
            if (config != null) {
                body.setType(URI.create(config.buildErrorTypeUri(errorCode)));
            }
            body.setProperty("errorCode", errorCode);
        }
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
    }

    public ResponseEntity<ProblemDetail> withRetryAfter(ResponseEntity<ProblemDetail> response) {
        return ResponseEntity.status(response.getStatusCode())
                .header(HttpHeaders.RETRY_AFTER, "1")
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(response.getBody());
    }
}
