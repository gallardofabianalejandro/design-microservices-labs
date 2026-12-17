package com.eshop.bff.api.rest;

import com.eshop.bff.domain.exception.InvalidQueryArgumentException;
import com.eshop.bff.domain.exception.UpstreamUnavailableException;
import com.eshop.bff.domain.model.OrderDetail;
import com.eshop.bff.domain.model.ProductResult;
import com.eshop.bff.domain.model.UserCredentials;
import com.eshop.bff.domain.port.in.OrderDetailQueries;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** Detalle de pedido compuesto (ordering + catalog) para clientes que no usan GraphQL. Sin logica: delega en el caso de uso. */
@RestController
class OrderDetailController {

    private final OrderDetailQueries details;

    OrderDetailController(OrderDetailQueries details) {
        this.details = details;
    }

    @GetMapping("/api/v1/orders/{id}/detail")
    ResponseEntity<OrderDetailResponse> detail(@PathVariable String id,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return details.detail(id, new UserCredentials(authorization))
                .map(OrderDetailResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @ExceptionHandler(InvalidQueryArgumentException.class)
    ProblemDetail invalid(InvalidQueryArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, String.valueOf(e.getMessage()));
    }

    @ExceptionHandler(UpstreamUnavailableException.class)
    ProblemDetail upstream(UpstreamUnavailableException e) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "Servicio no disponible: " + e.upstream());
        problem.setType(URI.create("about:blank"));
        return problem;
    }

    record OrderDetailResponse(String id, String status, @Nullable String rejectionReason, String total, String currency,
            Instant createdAt, boolean partial, List<LineResponse> lines) {

        static OrderDetailResponse from(OrderDetail d) {
            var o = d.order();
            return new OrderDetailResponse(o.id().toString(), o.status(), o.rejectionReason(), o.total(), o.currency(),
                    o.createdAt(), d.partial(), d.lines().stream().map(l -> new LineResponse(l.line().productId(),
                            l.line().name(), l.line().unitPrice(), l.line().quantity(), l.line().subtotal(),
                            CatalogView.from(l.product()))).toList());
        }
    }

    record LineResponse(long productId, String name, String unitPrice, int quantity, String subtotal, CatalogView catalog) {
    }

    /** Lo que catalog dice hoy: FOUND con precio e imagen, MISSING (ya no existe) o UNAVAILABLE (no se pudo consultar). */
    record CatalogView(String status, @Nullable String currentPrice, @Nullable String imageUrl) {

        static CatalogView from(ProductResult result) {
            return switch (result) {
                case ProductResult.Found f -> new CatalogView("FOUND", f.product().price(), f.product().imageUrl());
                case ProductResult.Missing m -> new CatalogView("MISSING", null, null);
                case ProductResult.Unavailable u -> new CatalogView("UNAVAILABLE", null, null);
            };
        }
    }
}
