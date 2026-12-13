package com.eshop.stock.domain.port.in;

import com.eshop.stock.domain.model.ReservationRequest;
import com.eshop.stock.domain.model.ReserveOutcome;

public interface ReserveStockUseCase {

    ReserveOutcome reserve(ReservationRequest request);
}
