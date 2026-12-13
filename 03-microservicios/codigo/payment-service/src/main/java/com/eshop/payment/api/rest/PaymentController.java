package com.eshop.payment.api.rest;

import com.eshop.payment.api.request.CreatePaymentRequest;
import com.eshop.payment.api.response.PaymentResponse;
import com.eshop.payment.domain.port.in.CapturePaymentUseCase;
import com.eshop.payment.domain.port.in.CreatePaymentUseCase;
import com.eshop.payment.domain.port.in.GetPaymentUseCase;
import com.eshop.payment.domain.port.in.RefundPaymentUseCase;
import com.nacionservicios.emv.errorhandling.web.ApiV1;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Cobros de pedidos; solo para servicios con scope internal. El alta exige Idempotency-Key y es seguro de reintentar. */
@ApiV1
@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    static final String REPLAYED = "Idempotency-Replayed";
    private static final int MAX_KEY_LENGTH = 100;

    private final CreatePaymentUseCase create;
    private final CapturePaymentUseCase capture;
    private final RefundPaymentUseCase refund;
    private final GetPaymentUseCase get;

    public PaymentController(
            CreatePaymentUseCase create, CapturePaymentUseCase capture, RefundPaymentUseCase refund, GetPaymentUseCase get) {
        this.create = create;
        this.capture = capture;
        this.refund = refund;
        this.get = get;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> create(
            @RequestHeader(name = IDEMPOTENCY_KEY) String idempotencyKey, @Valid @RequestBody CreatePaymentRequest request) {
        if (idempotencyKey.isBlank() || idempotencyKey.length() > MAX_KEY_LENGTH) {
            throw new InvalidIdempotencyKeyException();
        }
        var outcome = create.create(idempotencyKey, request.toDomain());
        var response = PaymentResponse.from(outcome.payment());
        var location = URI.create("/api/v1/payments/" + response.orderId());
        if (outcome.replayed()) {
            return ResponseEntity.ok().location(location).header(REPLAYED, "true").body(response);
        }
        return ResponseEntity.status(HttpStatus.CREATED).location(location).body(response);
    }

    @PostMapping("/{orderId}/refund")
    public ResponseEntity<Void> refund(@PathVariable UUID orderId) {
        refund.refund(orderId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{orderId}/capture")
    public ResponseEntity<Void> capture(@PathVariable UUID orderId) {
        capture.capture(orderId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{orderId}")
    public PaymentResponse get(@PathVariable UUID orderId) {
        return PaymentResponse.from(get.get(orderId));
    }
}
