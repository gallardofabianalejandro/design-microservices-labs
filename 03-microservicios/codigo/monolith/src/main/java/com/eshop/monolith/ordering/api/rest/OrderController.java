package com.eshop.monolith.ordering.api.rest;

import com.eshop.monolith.ordering.api.request.CheckoutRequest;
import com.eshop.monolith.ordering.api.response.CheckoutOutcome;
import com.eshop.monolith.ordering.api.response.OrderResponse;
import com.eshop.monolith.ordering.api.response.OrderSummaryResponse;
import com.eshop.monolith.ordering.domain.port.in.CheckoutUseCase;
import com.eshop.monolith.ordering.domain.port.in.GetOrderUseCase;
import com.eshop.monolith.ordering.domain.port.in.ListOrdersUseCase;
import com.eshop.monolith.shared.api.response.PageResponse;
import com.eshop.monolith.shared.api.rest.ApiV1;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Pedidos del usuario autenticado. El checkout exige Idempotency-Key (UUID) y es seguro de reintentar. */
@ApiV1
@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    static final String REPLAYED = "Idempotency-Replayed";

    private final CheckoutUseCase checkout;
    private final ListOrdersUseCase listOrders;
    private final GetOrderUseCase getOrder;

    public OrderController(CheckoutUseCase checkout, ListOrdersUseCase listOrders, GetOrderUseCase getOrder) {
        this.checkout = checkout;
        this.listOrders = listOrders;
        this.getOrder = getOrder;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> create(
            Authentication authentication,
            @RequestHeader(name = IDEMPOTENCY_KEY) String idempotencyKey,
            @Valid @RequestBody CheckoutRequest request) {
        var key = requireUuid(idempotencyKey);
        var outcome = CheckoutOutcome.from(
                checkout.checkout(authentication.getName(), request.shippingAddress().toDomain(), key));
        var location = URI.create("/api/v1/orders/" + outcome.order().id());
        if (outcome.replayed()) {
            return ResponseEntity.ok()
                    .location(location)
                    .header(REPLAYED, "true")
                    .body(outcome.order());
        }
        return ResponseEntity.status(HttpStatus.CREATED).location(location).body(outcome.order());
    }

    @GetMapping
    public PageResponse<OrderSummaryResponse> list(
            Authentication authentication,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(
                listOrders.listOrders(authentication.getName(), page, size), OrderSummaryResponse::from);
    }

    @GetMapping("/{id}")
    public OrderResponse get(Authentication authentication, @PathVariable UUID id) {
        return OrderResponse.from(getOrder.getOrder(authentication.getName(), id));
    }

    private static String requireUuid(String value) {
        try {
            return UUID.fromString(value).toString();
        } catch (IllegalArgumentException e) {
            throw new InvalidIdempotencyKeyException(value);
        }
    }
}
