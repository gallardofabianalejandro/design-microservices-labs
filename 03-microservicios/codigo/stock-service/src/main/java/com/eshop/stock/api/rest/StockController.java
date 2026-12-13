package com.eshop.stock.api.rest;

import com.eshop.stock.api.request.ReserveRequest;
import com.eshop.stock.api.response.ReservationResponse;
import com.eshop.stock.api.response.StockResponse;
import com.eshop.stock.domain.model.ReserveOutcome;
import com.eshop.stock.domain.port.in.CommitReservationUseCase;
import com.eshop.stock.domain.port.in.GetStockUseCase;
import com.eshop.stock.domain.port.in.ReleaseReservationUseCase;
import com.eshop.stock.domain.port.in.ReserveStockUseCase;
import com.nacionservicios.emv.errorhandling.web.ApiV1;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Inventario y reservas por pedido; solo para llamadas internas entre servicios. */
@ApiV1
@RestController
@RequestMapping("/api/v1")
public class StockController {

    static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    private final ReserveStockUseCase reserve;
    private final ReleaseReservationUseCase release;
    private final CommitReservationUseCase commit;
    private final GetStockUseCase stock;

    public StockController(ReserveStockUseCase reserve, ReleaseReservationUseCase release,
            CommitReservationUseCase commit, GetStockUseCase stock) {
        this.reserve = reserve;
        this.release = release;
        this.commit = commit;
        this.stock = stock;
    }

    @PostMapping("/reservations")
    public ResponseEntity<ReservationResponse> reserve(
            @RequestHeader(name = IDEMPOTENCY_KEY) String idempotencyKey, @Valid @RequestBody ReserveRequest request) {
        var outcome = reserve.reserve(request.toDomain(idempotencyKey));
        var status = outcome instanceof ReserveOutcome.Created ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(ReservationResponse.from(outcome.reservation()));
    }

    @PostMapping("/reservations/{orderId}/release")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable UUID orderId) {
        release.release(orderId);
    }

    @PostMapping("/reservations/{orderId}/commit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void commit(@PathVariable UUID orderId) {
        commit.commit(orderId);
    }

    @GetMapping("/stock/{productId}")
    public StockResponse stock(@PathVariable long productId) {
        return StockResponse.from(stock.get(productId));
    }
}
