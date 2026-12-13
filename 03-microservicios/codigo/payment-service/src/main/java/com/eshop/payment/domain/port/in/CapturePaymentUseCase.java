package com.eshop.payment.domain.port.in;

import java.util.UUID;

public interface CapturePaymentUseCase {

    void capture(UUID orderId);
}
