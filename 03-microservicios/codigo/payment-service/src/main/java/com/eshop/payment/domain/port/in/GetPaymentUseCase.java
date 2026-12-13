package com.eshop.payment.domain.port.in;

import com.eshop.payment.domain.model.Payment;
import java.util.UUID;

public interface GetPaymentUseCase {

    Payment get(UUID orderId);
}
